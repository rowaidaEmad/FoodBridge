package foodbridge.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import foodbridge.models.operations.Notification;
import foodbridge.patterns.singleton.DatabaseManager;

/**
 * Data access for Notification (connection from DatabaseManager).
 * Table: notifications; status PENDING = unread, READ = read.
 * Phase 2 columns (channel, subject, delivery_status, external_reference) come from
 * database/phase2_communication.sql. Until that file is applied, the Phase 1 columns are used alone,
 * so a database without it keeps working (new fields fall back to their defaults).
 */
public class NotificationRepository implements Repository<Notification> {
    private static final String PHASE1_COLUMNS = "id, recipient_user_id, message, status, created_at";
    private static final String PHASE2_COLUMNS = ", channel, subject, delivery_status, external_reference";
    private static final int DELIVERY_LOG_LIMIT = 200;

    /** Set once the Phase 2 columns are seen; never cached as missing, so applying the migration is picked up. */
    private static volatile boolean communicationColumnsFound;

    private DatabaseManager db;

    public NotificationRepository() {
        db = DatabaseManager.getInstance();
    }

    @Override
    public void add(Notification item) {
        try (Connection c = db.getConnection()) {
            boolean phase2 = hasCommunicationColumns(c);
            String sql = phase2
                    ? "INSERT INTO notifications(recipient_user_id, message, status, channel, subject, delivery_status,"
                            + " external_reference) VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id"
                    : "INSERT INTO notifications(recipient_user_id, message, status) VALUES (?, ?, ?) RETURNING id";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, item.getRecipientId());
                ps.setString(2, item.getMessage());
                ps.setString(3, item.isRead() ? Notification.READ : Notification.PENDING);
                if (phase2) {
                    ps.setString(4, item.getChannel() == null ? "IN_APP" : item.getChannel());
                    ps.setString(5, item.getSubject());
                    ps.setString(6, item.getDeliveryStatus() == null ? "SENT" : item.getDeliveryStatus());
                    ps.setString(7, item.getExternalReference());
                }
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        item.setId(rs.getInt("id"));
                    }
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Could not save notification: " + e.getMessage(), e);
        }
    }

    @Override
    public Notification findById(int id) {
        List<Notification> found = query(" WHERE id = ?", id);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Newest first. */
    public List<Notification> findByRecipient(int userId) {
        return query(" WHERE recipient_user_id = ? ORDER BY created_at DESC, id DESC", userId);
    }

    @Override
    public List<Notification> findAll() {
        return query(" ORDER BY created_at DESC, id DESC", 0);
    }

    /** Only the read flag can change. */
    @Override
    public void update(Notification item) {
        try (Connection c = db.getConnection();
                PreparedStatement ps = c.prepareStatement("UPDATE notifications SET status = ? WHERE id = ?")) {
            ps.setString(1, item.isRead() ? Notification.READ : Notification.PENDING);
            ps.setInt(2, item.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Could not update notification: " + e.getMessage(), e);
        }
    }

    @Override
    public void delete(int id) {
        try (Connection c = db.getConnection();
                PreparedStatement ps = c.prepareStatement("DELETE FROM notifications WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Could not delete notification: " + e.getMessage(), e);
        }
    }

    /** Marks every unread notification of the user as read; returns how many changed. */
    public int markAllAsRead(int userId) {
        try (Connection c = db.getConnection();
                PreparedStatement ps = c.prepareStatement(
                        "UPDATE notifications SET status = ? WHERE recipient_user_id = ? AND status <> ?")) {
            ps.setString(1, Notification.READ);
            ps.setInt(2, userId);
            ps.setString(3, Notification.READ);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Could not mark notifications as read: " + e.getMessage(), e);
        }
    }

    public int countUnread(int userId) {
        try (Connection c = db.getConnection();
                PreparedStatement ps = c.prepareStatement(
                        "SELECT COUNT(*) FROM notifications WHERE recipient_user_id = ? AND status <> ?")) {
            ps.setInt(1, userId);
            ps.setString(2, Notification.READ);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Could not count notifications: " + e.getMessage(), e);
        }
    }

    /** Email, SMS and social deliveries (every channel except IN_APP), newest first. Empty before the migration. */
    public List<Notification> findDeliveryLog() {
        try (Connection c = db.getConnection()) {
            if (!hasCommunicationColumns(c)) {
                return new ArrayList<>();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Could not load delivery log: " + e.getMessage(), e);
        }
        return query(" WHERE channel <> 'IN_APP' ORDER BY created_at DESC, id DESC LIMIT " + DELIVERY_LOG_LIMIT, 0);
    }

    private List<Notification> query(String filter, int id) {
        List<Notification> list = new ArrayList<>();
        try (Connection c = db.getConnection()) {
            boolean phase2 = hasCommunicationColumns(c);
            String select = "SELECT " + PHASE1_COLUMNS + (phase2 ? PHASE2_COLUMNS : "") + " FROM notifications";
            try (PreparedStatement ps = c.prepareStatement(select + filter)) {
                if (filter.contains("?")) {
                    ps.setInt(1, id);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(map(rs, phase2));
                    }
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Could not load notifications: " + e.getMessage(), e);
        }
        return list;
    }

    private static Notification map(ResultSet rs, boolean phase2) throws SQLException {
        Notification n = new Notification();
        n.setId(rs.getInt("id"));
        n.setRecipientId(rs.getInt("recipient_user_id"));
        n.setMessage(rs.getString("message"));
        n.setRead(Notification.READ.equals(rs.getString("status")));
        n.setCreatedAt(rs.getObject("created_at", OffsetDateTime.class)
                .atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime());
        if (phase2) {
            n.setChannel(rs.getString("channel"));
            n.setSubject(rs.getString("subject"));
            n.setDeliveryStatus(rs.getString("delivery_status"));
            n.setExternalReference(rs.getString("external_reference"));
        }
        return n;
    }

    private static boolean hasCommunicationColumns(Connection c) throws SQLException {
        if (!communicationColumnsFound) {
            try (ResultSet rs = c.getMetaData().getColumns(null, null, "notifications", "delivery_status")) {
                communicationColumnsFound = rs.next();
            }
        }
        return communicationColumnsFound;
    }
}
