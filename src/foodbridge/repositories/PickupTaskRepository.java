package foodbridge.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import foodbridge.models.donations.FoodDonation;
import foodbridge.models.enums.PickupTaskStatus;
import foodbridge.models.lookups.Area;
import foodbridge.models.lookups.DonationStatus;
import foodbridge.models.operations.PickupTask;
import foodbridge.models.operations.VolunteerHours;
import foodbridge.models.users.Beneficiary;
import foodbridge.models.users.Donor;
import foodbridge.models.users.User;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.singleton.DatabaseManager;

/**
 * Data access for PickupTask (connection from DatabaseManager).
 */
public class PickupTaskRepository implements Repository<PickupTask> {
    private static final String SELECT_TASKS =
            "SELECT t.id, t.status, t.required_skill, t.food_donation_id, t.volunteer_id, t.beneficiary_id,"
            + " t.pickup_time, t.delivery_time, t.hours_spent, fd.pickup_window, d.donor_id,"
            + " d.area_id, ar.city, ar.district, b.name AS beneficiary_name,"
            + " string_agg(fi.name || ' ' || trim_scale(fi.quantity), ', ' ORDER BY fi.id) AS items"
            + " FROM pickup_tasks t"
            + " JOIN food_donations fd ON fd.donation_id = t.food_donation_id"
            + " JOIN donations d ON d.id = t.food_donation_id"
            + " LEFT JOIN food_items fi ON fi.food_donation_id = t.food_donation_id"
            + " LEFT JOIN areas ar ON ar.id = d.area_id"
            + " LEFT JOIN users b ON b.id = t.beneficiary_id";
    private static final String STILL_POSTED =
            " AND d.status_id = (SELECT id FROM donation_statuses WHERE name = 'Posted')";
    private static final String GROUP_AND_ORDER =
            " GROUP BY t.id, fd.pickup_window, d.donor_id, d.area_id, ar.city, ar.district, b.name ORDER BY t.id";

    private final DatabaseManager db;

    public PickupTaskRepository() {
        db = DatabaseManager.getInstance();
    }

    @Override
    public void add(PickupTask item) {
        String sql = "INSERT INTO pickup_tasks(food_donation_id, beneficiary_id, required_skill) VALUES (?, ?, ?)";
        try (Connection c = db.getConnection();
                PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, item.getDonation().getId());
            JdbcSupport.setNullableInt(ps, 2, idOf(item.getBeneficiary()));
            ps.setString(3, item.getRequiredSkill());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    item.setId(rs.getInt(1));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Could not add task: " + e.getMessage(), e);
        }
    }

    @Override
    public PickupTask findById(int id) {
        List<PickupTask> tasks = query(" WHERE t.id = ?", id);
        return tasks.isEmpty() ? null : tasks.get(0);
    }

    @Override
    public List<PickupTask> findAll() {
        return query("");
    }

    public List<PickupTask> findAvailable() {
        return query(" WHERE t.status = 'PENDING'" + STILL_POSTED);
    }

    /** Pending tasks whose donation is in the given area. */
    public List<PickupTask> findAvailableInArea(int areaId) {
        return query(" WHERE t.status = 'PENDING' AND d.area_id = ?" + STILL_POSTED, areaId);
    }

    /**
     * Creates a pending task for a new food donation. The beneficiary is the active beneficiary in the
     * donation's area (any active beneficiary if none lives there), so the delivery has someone to go to.
     */
    public void addForDonation(int foodDonationId, Integer areaId) {
        String sql = "INSERT INTO pickup_tasks(food_donation_id, beneficiary_id)"
                + " SELECT ?, (SELECT b.user_id FROM beneficiaries b JOIN users u ON u.id = b.user_id"
                + " WHERE u.is_active ORDER BY (u.area_id IS NOT DISTINCT FROM ?) DESC, b.user_id LIMIT 1)";
        try (Connection c = db.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, foodDonationId);
            JdbcSupport.setNullableInt(ps, 2, areaId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Could not create pickup task: " + e.getMessage(), e);
        }
    }

<<<<<<< HEAD
    public PickupTask findByDonation(int foodDonationId) {
        List<PickupTask> tasks = query(" WHERE t.food_donation_id = ?", foodDonationId);
        return tasks.isEmpty() ? null : tasks.get(0);
=======
    /**
     * Cancels the open (PENDING or ASSIGNED) task of a food donation in one statement. Returns the id of the
     * volunteer who had accepted it, or null if nobody had or there was no open task. Used by the donation
     * cancel workflow (DonationWorkflowFacade); a PickupTask CancelledState can call it too.
     */
    public Integer cancelOpenTaskForDonation(int foodDonationId) {
        CancelledTask cancelled = cancelOpenTask(foodDonationId);
        return cancelled == null ? null : cancelled.volunteerId();
    }

    /** Who a cancelled task involved: the volunteer who had accepted it and the beneficiary it was for (either may be null). */
    public record CancelledTask(Integer volunteerId, Integer beneficiaryId) { }

    /**
     * Same statement as cancelOpenTaskForDonation, but also returns the task's beneficiary so they can be told.
     * Returns null if the donation had no open task.
     */
    public CancelledTask cancelOpenTask(int foodDonationId) {
        String sql = "UPDATE pickup_tasks SET status = 'CANCELLED'"
                + " WHERE food_donation_id = ? AND status IN ('PENDING','ASSIGNED')"
                + " RETURNING volunteer_id, beneficiary_id";
        try (Connection c = db.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, foodDonationId);
            CancelledTask result = null;
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int volunteer = rs.getInt(1);
                    Integer volunteerId = rs.wasNull() ? null : volunteer;
                    int beneficiary = rs.getInt(2);
                    Integer beneficiaryId = rs.wasNull() ? null : beneficiary;
                    if (result == null) {
                        result = new CancelledTask(volunteerId, beneficiaryId);
                    }
                }
            }
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("Could not cancel pickup task: " + e.getMessage(), e);
        }
>>>>>>> origin/Merged
    }

    public List<PickupTask> findByVolunteer(int volunteerId) {
        return query(" WHERE t.volunteer_id = ?", volunteerId);
    }

    @Override
    public void update(PickupTask item) {
        String sql = "UPDATE pickup_tasks SET volunteer_id = ?, beneficiary_id = ?, status = ?, pickup_time = ?,"
                + " delivery_time = ?, hours_spent = ?, required_skill = ? WHERE id = ?";
        try (Connection c = db.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            JdbcSupport.setNullableInt(ps, 1, idOf(item.getVolunteer()));
            JdbcSupport.setNullableInt(ps, 2, idOf(item.getBeneficiary()));
            ps.setString(3, item.getStatus().name());
            ps.setTimestamp(4, JdbcSupport.toTimestamp(item.getPickupTime()));
            ps.setTimestamp(5, JdbcSupport.toTimestamp(item.getDeliveryTime()));
            ps.setDouble(6, item.getHoursSpent());
            ps.setString(7, item.getRequiredSkill());
            ps.setInt(8, item.getId());
            if (ps.executeUpdate() == 0) {
                throw new IllegalArgumentException("No task with id " + item.getId());
            }
        } catch (SQLException e) {
            throw new RuntimeException("Could not update task: " + e.getMessage(), e);
        }
    }

    @Override
    public void delete(int id) {
        try (Connection c = db.getConnection();
                PreparedStatement ps = c.prepareStatement("DELETE FROM pickup_tasks WHERE id = ?")) {
            ps.setInt(1, id);
            if (ps.executeUpdate() == 0) {
                throw new IllegalArgumentException("No task with id " + id);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Could not delete task: " + e.getMessage(), e);
        }
    }

    /** Takes a pending task for a volunteer. Returns false if someone else got it first. */
    public boolean claim(int taskId, int volunteerId) {
        String sql = "UPDATE pickup_tasks SET volunteer_id = ?, status = 'ASSIGNED' WHERE id = ? AND status = 'PENDING'"
                + " AND food_donation_id IN (SELECT d.id FROM donations d WHERE TRUE" + STILL_POSTED + ")";
        return changesOneRow(sql, volunteerId, taskId);
    }

    public boolean release(int taskId, int volunteerId) {
        String sql = "UPDATE pickup_tasks SET volunteer_id = NULL, status = 'PENDING'"
                + " WHERE id = ? AND volunteer_id = ? AND status = 'ASSIGNED'";
        return changesOneRow(sql, taskId, volunteerId);
    }

<<<<<<< HEAD
    public boolean reassign(int taskId, int volunteerId) {
        String sql = "UPDATE pickup_tasks SET volunteer_id = ? WHERE id = ? AND status = 'ASSIGNED'";
        return changesOneRow(sql, volunteerId, taskId);
    }

    public boolean cancel(int taskId) {
        String sql = "UPDATE pickup_tasks SET status = 'CANCELLED' WHERE id = ? AND status IN ('PENDING', 'ASSIGNED')";
        try (Connection c = db.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, taskId);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new RuntimeException("Could not cancel task: " + e.getMessage(), e);
=======
    public void savePickedUp(PickupTask task) {
        JdbcSupport.inTransaction(db, "Could not save pickup", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE pickup_tasks SET status = ?, pickup_time = ? WHERE id = ?")) {
                ps.setString(1, task.getStatus().name());
                ps.setTimestamp(2, JdbcSupport.toTimestamp(task.getPickupTime()));
                ps.setInt(3, task.getId());
                ps.executeUpdate();
            }
            moveDonation(c, task.getDonation().getId(), DonationStatus.PICKED_UP, DonationStatus.POSTED);
        });
    }

    /**
     * Moves the donation to the new status only if it is currently in one of the given statuses (so a Cancelled or
     * Expired donation is never overwritten). Does nothing if the status row is missing from donation_statuses.
     */
    private static void moveDonation(Connection c, int donationId, String newStatus, String... from)
            throws SQLException {
        String sql = "UPDATE donations SET status_id = s.id FROM donation_statuses s"
                + " WHERE s.name = ? AND donations.id = ?"
                + " AND donations.status_id IN (SELECT id FROM donation_statuses WHERE name = ANY (?))";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, newStatus);
            ps.setInt(2, donationId);
            ps.setArray(3, c.createArrayOf("text", from));
            ps.executeUpdate();
>>>>>>> origin/Merged
        }
    }

    public void savePickedUp(PickupTask task) {
        JdbcSupport.inTransaction(db, "Could not save pickup", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE pickup_tasks SET status = ?, pickup_time = ? WHERE id = ? AND status = 'ASSIGNED'")) {
                ps.setString(1, task.getStatus().name());
                ps.setTimestamp(2, JdbcSupport.toTimestamp(task.getPickupTime()));
                ps.setInt(3, task.getId());
                requireOneRow(ps.executeUpdate());
            }
            setDonationStatus(c, task.getId(), DonationStatus.PICKED_UP);
        });
    }

    /** Saves the delivery, its distribution and the volunteer's hours together. */
    public void completeDelivery(PickupTask task) {
        JdbcSupport.inTransaction(db, "Could not complete delivery", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE pickup_tasks SET status = ?, delivery_time = ?, hours_spent = ?"
                    + " WHERE id = ? AND status = 'PICKED_UP'")) {
                ps.setString(1, task.getStatus().name());
                ps.setTimestamp(2, JdbcSupport.toTimestamp(task.getDeliveryTime()));
                ps.setDouble(3, task.getHoursSpent());
                ps.setInt(4, task.getId());
                requireOneRow(ps.executeUpdate());
            }
            setDonationStatus(c, task.getId(), DonationStatus.DELIVERED);
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO distributions(food_donation_id, beneficiary_id, volunteer_id, pickup_task_id, quantity)"
                    + " SELECT t.food_donation_id, t.beneficiary_id, t.volunteer_id, t.id,"
                    + " (SELECT SUM(i.quantity) FROM food_items i WHERE i.food_donation_id = t.food_donation_id)"
                    + " FROM pickup_tasks t WHERE t.id = ?")) {
                ps.setInt(1, task.getId());
                ps.executeUpdate();
            }
            moveDonation(c, task.getDonation().getId(), DonationStatus.DELIVERED,
                    DonationStatus.POSTED, DonationStatus.PICKED_UP);
            VolunteerRepository.recordHours(c, task.getVolunteer().getId(), task.getHoursSpent(),
                    VolunteerHours.PICKUP, "Pickup task #" + task.getId());
        });
    }

    private List<PickupTask> query(String where, int... params) {
        List<PickupTask> tasks = new ArrayList<>();
        try (Connection c = db.getConnection();
                PreparedStatement ps = c.prepareStatement(SELECT_TASKS + where + GROUP_AND_ORDER)) {
            for (int i = 0; i < params.length; i++) {
                ps.setInt(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tasks.add(map(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Could not load tasks: " + e.getMessage(), e);
        }
        return tasks;
    }

    private static void setDonationStatus(Connection c, int taskId, String status) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE donations SET status_id = (SELECT id FROM donation_statuses WHERE name = ?)"
                + " WHERE id = (SELECT food_donation_id FROM pickup_tasks WHERE id = ?)")) {
            ps.setString(1, status);
            ps.setInt(2, taskId);
            ps.executeUpdate();
        }
    }

    private static void requireOneRow(int rows) {
        if (rows != 1) {
            throw new IllegalStateException("This task was already updated. Refresh and try again.");
        }
    }

    private boolean changesOneRow(String sql, int first, int second) {
        try (Connection c = db.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, first);
            ps.setInt(2, second);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new RuntimeException("Could not update task: " + e.getMessage(), e);
        }
    }

    private PickupTask map(ResultSet rs) throws SQLException {
        PickupTask task = new PickupTask();
        task.setId(rs.getInt("id"));
        task.setStatus(PickupTaskStatus.valueOf(rs.getString("status")));
        task.setRequiredSkill(rs.getString("required_skill"));
        task.setPickupTime(JdbcSupport.getDateTime(rs, "pickup_time"));
        task.setDeliveryTime(JdbcSupport.getDateTime(rs, "delivery_time"));
        task.setHoursSpent(rs.getDouble("hours_spent"));
        task.setItemsSummary(rs.getString("items"));
        task.setDonation(mapDonation(rs));
        int areaId = rs.getInt("area_id");
        if (!rs.wasNull()) {
            task.setArea(new Area(areaId, rs.getString("city"), rs.getString("district")));
        }
        int volunteerId = rs.getInt("volunteer_id");
        if (!rs.wasNull()) {
            Volunteer volunteer = new Volunteer();
            volunteer.setId(volunteerId);
            task.setVolunteer(volunteer);
        }
        int beneficiaryId = rs.getInt("beneficiary_id");
        if (!rs.wasNull()) {
            Beneficiary beneficiary = new Beneficiary();
            beneficiary.setId(beneficiaryId);
            beneficiary.setName(rs.getString("beneficiary_name"));
            task.setBeneficiary(beneficiary);
        }
        return task;
    }

    private FoodDonation mapDonation(ResultSet rs) throws SQLException {
        Donor donor = new Donor();
        donor.setId(rs.getInt("donor_id"));
        FoodDonation donation = new FoodDonation(donor);
        donation.setId(rs.getInt("food_donation_id"));
        donation.setPickupWindow(rs.getString("pickup_window"));
        return donation;
    }

    private static Integer idOf(User user) {
        return user == null ? null : user.getId();
    }
}
