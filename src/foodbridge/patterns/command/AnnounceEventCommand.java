package foodbridge.patterns.command;

import java.util.Objects;

import foodbridge.controllers.EventController;
import foodbridge.models.operations.Event;

// Command pattern - ConcreteCommand (non-undoable audited command)
/**
 * Broadcasts an event announcement to registered volunteers via EventController.
 * Returns isUndoable() = false so the action is recorded in audit_logs without
 * polluting the Undo stack (sent notifications cannot be "unsent").
 */
public class AnnounceEventCommand implements Command {
    private final EventController eventController;
    private final int eventId;
    private final String eventTitle;
    private final String message;

    public AnnounceEventCommand(EventController eventController, Event event, String message) {
        this(eventController, Objects.requireNonNull(event, "Event is required.").getId(), event.getTitle(), message);
    }

    public AnnounceEventCommand(EventController eventController, int eventId, String eventTitle, String message) {
        this.eventController = Objects.requireNonNull(eventController, "EventController is required.");
        this.eventId = eventId;
        this.eventTitle = eventTitle == null ? "" : eventTitle;
        this.message = message;
    }

    @Override
    public void execute() {
        eventController.announceChange(eventId, message);
    }

    @Override
    public void undo() {
        throw new UnsupportedOperationException("Event announcements cannot be undone once sent.");
    }

    @Override
    public boolean isUndoable() {
        return false;
    }

    @Override
    public String getName() {
        return "AnnounceEvent";
    }

    @Override
    public String getDescription() {
        String target = eventTitle.isBlank() ? "event #" + eventId : "event #" + eventId + " (\"" + eventTitle + "\")";
        String preview = message == null ? "" : message.trim();
        if (preview.length() > 60) {
            preview = preview.substring(0, 57) + "...";
        }
        return "Announced to " + target + ": \"" + preview + "\"";
    }
}
