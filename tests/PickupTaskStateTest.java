import java.math.BigDecimal;
import java.sql.Connection;
import java.util.List;

import foodbridge.controllers.AuthController;
import foodbridge.controllers.DonationController;
import foodbridge.controllers.PickupController;
import foodbridge.models.donations.DonationDetails;
import foodbridge.models.donations.FoodDonation;
import foodbridge.models.donations.FoodItem;
import foodbridge.models.enums.PickupTaskStatus;
import foodbridge.models.lookups.DonationStatus;
import foodbridge.models.operations.PickupTask;
import foodbridge.models.users.Beneficiary;
import foodbridge.models.users.Donor;
import foodbridge.models.users.User;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.singleton.DatabaseManager;
import foodbridge.repositories.DistributionRepository;
import foodbridge.repositories.FoodCategoryRepository;
import foodbridge.repositories.PickupTaskRepository;
import foodbridge.repositories.UnitRepository;
import foodbridge.repositories.UserRepository;
import foodbridge.services.PickupTaskService;

public class PickupTaskStateTest {
    private static int assertions;
    private static final UserRepository users = new UserRepository();
    private static final DonationController donations = new DonationController();
    private static final PickupTaskService pickups = new PickupTaskService();
    private static final PickupTaskRepository tasks = new PickupTaskRepository();

    public static void main(String[] args) throws Exception {
        try (Connection c = DatabaseManager.getInstance().getConnection()) {
            if (!"foodbridge_state_test".equals(c.getCatalog())) {
                throw new IllegalStateException("Refusing to modify a non-test database");
            }
        }
        transitions();
        database();
        System.out.println("PASS: " + assertions + " pickup State assertions.");
        System.exit(0);
    }

    private static void transitions() {
        for (PickupTaskStatus status : PickupTaskStatus.values()) {
            boolean pending = status == PickupTaskStatus.PENDING;
            boolean assigned = status == PickupTaskStatus.ASSIGNED;
            move(status, t -> t.assign(new Volunteer()), pending ? PickupTaskStatus.ASSIGNED : null);
            move(status, PickupTask::decline, assigned ? PickupTaskStatus.PENDING : null);
            move(status, PickupTask::markPickedUp, assigned ? PickupTaskStatus.PICKED_UP : null);
            move(status, PickupTask::markDelivered,
                    status == PickupTaskStatus.PICKED_UP ? PickupTaskStatus.DELIVERED : null);
            move(status, PickupTask::cancel, pending || assigned ? PickupTaskStatus.CANCELLED : null);
        }
    }

    /** expected == null means the move must be refused. */
    private static void move(PickupTaskStatus from, java.util.function.Consumer<PickupTask> action,
            PickupTaskStatus expected) {
        PickupTask task = new PickupTask();
        task.setDonation(new FoodDonation(new Donor()));
        task.setVolunteer(new Volunteer());
        task.setBeneficiary(new Beneficiary());
        task.setStatus(from);
        if (expected == null) {
            rejects(() -> action.accept(task), "Move from " + from + " is refused");
            check(task.getStatus() == from, "A refused move keeps " + from);
        } else {
            action.accept(task);
            check(task.getStatus() == expected, from + " moves to " + expected);
        }
    }

    private static void database() {
        Donor donor = add(new Donor(), "donor");
        Volunteer volunteer = new Volunteer();
        volunteer.setHasTransport(true);
        add(volunteer, "volunteer");
        Volunteer other = new Volunteer();
        other.setHasTransport(true);
        add(other, "other");
        Beneficiary beneficiary = new Beneficiary();
        beneficiary.setHouseholdSize(2);
        add(beneficiary, "beneficiary");

        int donation = donate(donor);
        int id = tasks.findByDonation(donation).getId();
        check(pickups.acceptTask(id, volunteer.getId()), "Accept");
        check(!pickups.acceptTask(id, other.getId()), "A taken task cannot be accepted again");
        rejects(() -> pickups.markDelivered(id, volunteer.getId()), "A reloaded assigned task cannot be delivered");
        pickups.reassignTask(id, other.getId());
        check(tasks.findById(id).getVolunteer().getId() == other.getId(), "Reassigned");
        pickups.markPickedUp(id, other.getId());
        check(status(donation).equals(DonationStatus.PICKED_UP), "Donation is Picked up");
        rejects(() -> pickups.cancelTaskForDonation(donation, "test"), "Picked up food cannot be cancelled");
        pickups.markDelivered(id, other.getId());
        check(status(donation).equals(DonationStatus.DELIVERED), "Donation is Delivered");
        rejects(() -> pickups.markDelivered(id, other.getId()), "A task is delivered once");
        check(new DistributionRepository().findByBeneficiary(beneficiary.getId()).size() == 1, "One distribution");
        check(((Volunteer) users.findById(other.getId())).getTotalHours() == 0.25, "Hours credited once");

        int pendingDonation = donate(donor);
        check(pickups.cancelTaskForDonation(pendingDonation, "test"), "Cancel a pending task");
        check(!pickups.cancelTaskForDonation(pendingDonation, "test"), "Nothing left to cancel");

        int assignedDonation = donate(donor);
        int assignedId = tasks.findByDonation(assignedDonation).getId();
        pickups.assignTask(assignedId, volunteer.getId());
        pickups.cancelTask(assignedId, "test");
        check(tasks.findById(assignedId).getStatus() == PickupTaskStatus.CANCELLED, "Cancel an assigned task");

        int cancelled = donate(donor);
        donations.cancelDonation(cancelled);
        check(pickups.viewAvailableTasks(volunteer.getId(), null).isEmpty(), "A cancelled donation is not offered");

        try {
            new PickupController(new AuthController()).listAll();
            throw new AssertionError("Admin actions need a session");
        } catch (SecurityException expected) {
            assertions++;
        }
    }

    private static int donate(Donor donor) {
        FoodItem item = new FoodItem();
        item.setName("Rice");
        item.setQuantity(4);
        item.setCategory(new FoodCategoryRepository().findAll().get(0));
        item.setUnit(new UnitRepository().findAll().get(0));
        DonationDetails details = new DonationDetails();
        details.setDonor(donor);
        details.setItems(List.of(item));
        return donations.createDonation("food", details);
    }

    private static String status(int donation) {
        return donations.getDonation(donation).getStatus().getName();
    }

    private static <T extends User> T add(T user, String name) {
        user.setName("Test " + name);
        user.changeEmail(name + "@example.test");
        user.setPasswordHash("test-only");
        users.add(user);
        return user;
    }

    private static void check(boolean ok, String message) {
        assertions++;
        if (!ok) throw new AssertionError(message);
    }

    private static void rejects(Runnable action, String message) {
        assertions++;
        try {
            action.run();
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError(message);
    }
}
