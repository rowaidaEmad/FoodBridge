package foodbridge.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import foodbridge.models.operations.AuditLogEntry;
import foodbridge.patterns.singleton.DatabaseManager;

/**
 * Persists and queries Command Pattern audit trail rows in PostgreSQL audit_logs.
 */
public class AuditLogRepository {
    private static final String SELECT_LOGS =
            "SELECT a.id, a.actor_user_id, COALESCE(u.name, 'System') AS actor_name,"
            + " a.command_name, a.description, a.status, a.created_at"
            + " FROM audit_logs a LEFT JOIN users u ON u.id = a.actor_user_id";

    private final DatabaseManager db;

    public AuditLogRepository() {
        this.db = DatabaseManager.getInstance();
    }

    public void record(Integer actorUserId, String commandName, String description, String status) {
        String sql = "INSERT INTO audit_logs(actor_user_id, command_name, description, status) VALUES (?, ?, ?, ?)";
        try (Connection c = db.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            if (actorUserId == null || actorUserId <= 0) {
                ps.setNull(1, Types.BIGINT);
            } else {
                ps.setInt(1, actorUserId);
            }
            ps.setString(2, commandName);
            ps.setString(3, description);
            ps.setString(4, status);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Could not save audit log entry: " + e.getMessage(), e);
        }
    }

    public List<AuditLogEntry> findRecent(int limit) {
        int safeLimit = Math.max(1, limit);
        List<AuditLogEntry> entries = new ArrayList<>();
        try (Connection c = db.getConnection();
                PreparedStatement ps = c.prepareStatement(
                        SELECT_LOGS + " ORDER BY a.created_at DESC, a.id DESC LIMIT ?")) {
            ps.setInt(1, safeLimit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    entries.add(map(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Could not load audit log: " + e.getMessage(), e);
        }
        return entries;
    }

    public List<AuditLogEntry> findByActor(int actorUserId) {
        List<AuditLogEntry> entries = new ArrayList<>();
        try (Connection c = db.getConnection();
                PreparedStatement ps = c.prepareStatement(
                        SELECT_LOGS + " WHERE a.actor_user_id = ? ORDER BY a.created_at DESC, a.id DESC")) {
            ps.setInt(1, actorUserId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    entries.add(map(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Could not load actor audit log: " + e.getMessage(), e);
        }
        return entries;
    }

    private AuditLogEntry map(ResultSet rs) throws SQLException {
        int rawActor = rs.getInt("actor_user_id");
        Integer actorId = rs.wasNull() ? null : rawActor;
        return new AuditLogEntry(
                rs.getLong("id"),
                actorId,
                rs.getString("actor_name"),
                rs.getString("command_name"),
                rs.getString("description"),
                rs.getString("status"),
                JdbcSupport.getDateTime(rs, "created_at"));
    }
}
