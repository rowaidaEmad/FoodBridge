package foodbridge.patterns.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import foodbridge.models.operations.AuditLogEntry;

// Command pattern - MacroCommand (Composite Command)
/**
 * Executes a sequence of Command objects as a single atomic unit, automatically
 * rolling back already-completed steps if a later step fails, and undoing all
 * executed steps in reverse order on undo().
 */
public class MacroCommand implements Command {

    @FunctionalInterface
    interface AuditLogger {
        void log(String commandName, String description, String status);
    }

    private final String name;
    private final String description;
    private final List<Command> commands;
    private final List<Command> executed = new ArrayList<>();

    public MacroCommand(String name, String description, List<Command> commands) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Macro command name is required.");
        }
        Objects.requireNonNull(commands, "Commands list is required.");
        if (commands.isEmpty()) {
            throw new IllegalArgumentException("Macro command requires at least one sub-command.");
        }
        this.name = name.trim();
        this.description = (description == null || description.isBlank()) ? this.name : description.trim();
        this.commands = List.copyOf(commands);
    }

    @Override
    public void execute() {
        execute(null);
    }

    void execute(AuditLogger logger) {
        executed.clear();
        log(logger, name, "BEGIN " + name, AuditLogEntry.EXECUTE);
        for (Command cmd : commands) {
            try {
                if (cmd instanceof MacroCommand nested) {
                    nested.execute(logger);
                } else {
                    cmd.execute();
                    log(logger, cmd.getName(), cmd.getDescription(), AuditLogEntry.EXECUTE);
                }
                executed.add(cmd);
            } catch (RuntimeException failure) {
                rollbackExecuted(failure);
                logSafe(logger, name, "ROLLED_BACK " + name, AuditLogEntry.UNDO, failure);
                throw failure;
            }
        }
        log(logger, name, "COMMITTED " + name, AuditLogEntry.EXECUTE);
    }

    @Override
    public void undo() {
        undo(null);
    }

    void undo(AuditLogger logger) {
        if (executed.isEmpty()) {
            throw new IllegalStateException("Cannot undo macro command before it has executed.");
        }
        log(logger, name, "BEGIN UNDO " + name, AuditLogEntry.UNDO);
        for (int i = executed.size() - 1; i >= 0; i--) {
            Command cmd = executed.get(i);
            if (cmd.isUndoable()) {
                if (cmd instanceof MacroCommand nested) {
                    nested.undo(logger);
                } else {
                    cmd.undo();
                    log(logger, cmd.getName(), cmd.getDescription(), AuditLogEntry.UNDO);
                }
            }
        }
        executed.clear();
        log(logger, name, "COMMITTED UNDO " + name, AuditLogEntry.UNDO);
    }

    @Override
    public boolean isUndoable() {
        return commands.stream().anyMatch(Command::isUndoable);
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getDescription() {
        return description;
    }

    public List<Command> getCommands() {
        return Collections.unmodifiableList(commands);
    }

    private void rollbackExecuted(RuntimeException originalFailure) {
        for (int i = executed.size() - 1; i >= 0; i--) {
            Command cmd = executed.get(i);
            if (cmd.isUndoable()) {
                try {
                    cmd.undo();
                } catch (RuntimeException rollbackFailure) {
                    originalFailure.addSuppressed(rollbackFailure);
                }
            }
        }
        executed.clear();
    }

    private static void log(AuditLogger logger, String commandName, String description, String status) {
        if (logger != null) {
            logger.log(commandName, description, status);
        }
    }

    private static void logSafe(AuditLogger logger, String commandName, String description,
            String status, RuntimeException primaryFailure) {
        if (logger == null) {
            return;
        }
        try {
            logger.log(commandName, description, status);
        } catch (RuntimeException auditFailure) {
            primaryFailure.addSuppressed(auditFailure);
        }
    }
}
