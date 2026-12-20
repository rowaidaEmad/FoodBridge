package foodbridge.patterns.command;

import java.util.Objects;

import foodbridge.controllers.EventController;

// Command pattern - ConcreteCommand
/**
 * Cancels a scheduled event via EventController (EventServiceProxy) and reopens
 * it back to SCHEDULED on undo().
 */
public class CancelEventCommand implements Command {
    private final EventController eventController;
    private final int eventId;
    private final String eventTitle;

    public CancelEventCommand(EventController eventController, int eventId, String eventTitle) {
        this.eventController = Objects.requireNonNull(eventController, "EventController is required.");
        this.eventId = eventId;
        this.eventTitle = eventTitle == null ? "" : eventTitle;
    }

    @Override
    public void execute() {
        boolean cancelled = eventController.cancelEvent(eventId);
        if (!cancelled) {
            throw new IllegalStateException("Event #" + eventId + " is already cancelled or does not exist.");
        }
    }

    @Override
    public void undo() {
        boolean reopened = eventController.reopenEvent(eventId);
        if (!reopened) {
            throw new IllegalStateException("Event #" + eventId + " could not be reopened.");
        }
    }

    @Override
    public String getName() {
        return "CancelEvent";
    }

    @Override
    public String getDescription() {
        return eventTitle.isBlank()
                ? "Cancelled event #" + eventId
                : "Cancelled event #" + eventId + " (\"" + eventTitle + "\")";
    }
}
