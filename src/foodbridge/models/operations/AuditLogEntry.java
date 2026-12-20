package foodbridge.models.operations;

import java.time.LocalDateTime;

/**
 * Audit trail entry persisted whenever a Command executes or is undone.
 */
public class AuditLogEntry {
    public static final String EXECUTE = "EXECUTE";
    public static final String UNDO = "UNDO";

    private long id;
    private Integer actorUserId;
    private String actorName;
    private String commandName;
    private String description;
    private String status;
    private LocalDateTime createdAt;

    public AuditLogEntry() {
    }

    public AuditLogEntry(long id, Integer actorUserId, String actorName, String commandName,
            String description, String status, LocalDateTime createdAt) {
        this.id = id;
        this.actorUserId = actorUserId;
        this.actorName = actorName;
        this.commandName = commandName;
        this.description = description;
        this.status = status;
        this.createdAt = createdAt;
    }

    public long getId() {
        return id;
    }

    public Integer getActorUserId() {
        return actorUserId;
    }

    public String getActorName() {
        return actorName;
    }

    public String getCommandName() {
        return commandName;
    }

    public String getDescription() {
        return description;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
