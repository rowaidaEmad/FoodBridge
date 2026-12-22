package foodbridge.patterns.command;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

import foodbridge.controllers.AuthController;
import foodbridge.models.operations.AuditLogEntry;
import foodbridge.models.users.User;
import foodbridge.repositories.AuditLogRepository;

// command pattern : invoker
public class CommandInvoker {

    private final Deque<Command> undoStack = new ArrayDeque<>();

    private final AuthController authController;
    private final AuditLogRepository auditRepository;

    public CommandInvoker(AuthController authController) {
        this(authController, new AuditLogRepository());
    }

    public CommandInvoker(AuthController authController, AuditLogRepository auditRepository) {
        this.authController = Objects.requireNonNull(authController, "AuthController is required.");
        this.auditRepository = Objects.requireNonNull(auditRepository, "AuditLogRepository is required.");
    }

    public synchronized void execute(Command command) {
        Objects.requireNonNull(command, "Command is required.");
        if (command instanceof MacroCommand macro) {
            macro.execute(this::recordAudit);
            if (macro.isUndoable()) {
                undoStack.push(macro);
            }
            return;
        }
        command.execute();
        if (command.isUndoable()) {
            undoStack.push(command);
        }
        recordAudit(command.getName(), command.getDescription(), AuditLogEntry.EXECUTE);
    }

    public synchronized Command undoLast() {

        if (undoStack.isEmpty()) {
            throw new IllegalStateException("Nothing to undo.");
        }

        Command command = undoStack.peek();
        if (command instanceof MacroCommand macro) {
            macro.undo(this::recordAudit);
            undoStack.pop();
            return macro;
        }
        command.undo();
        undoStack.pop();

        recordAudit(command.getName(), command.getDescription(), AuditLogEntry.UNDO);
        return command;
    }

    public synchronized boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public synchronized int undoDepth() {
        return undoStack.size();
    }

    public synchronized String peekUndoDescription() {
        return undoStack.isEmpty() ? null : undoStack.peek().getDescription();
    }

    public synchronized List<Command> getUndoStackSnapshot() {
        return new ArrayList<>(undoStack);
    }

    public List<AuditLogEntry> getRecentAuditLogs(int limit) {
        return auditRepository.findRecent(limit);
    }

    public List<AuditLogEntry> getAuditLogsForActor(int actorUserId) {
        return auditRepository.findByActor(actorUserId);
    }

    private void recordAudit(String commandName, String description, String status) {
        User current = authController.getCurrentUser();
        Integer actorId = current != null && current.getId() > 0 ? current.getId() : null;
        auditRepository.record(actorId, commandName, description, status);
    }
}
