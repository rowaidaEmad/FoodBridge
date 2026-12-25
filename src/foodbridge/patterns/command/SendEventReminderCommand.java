package foodbridge.patterns.command;

import java.util.Objects;

import foodbridge.controllers.EventController;
import foodbridge.models.operations.Event;

// Command pattern - ConcreteCommand (non-undoable audited command)
/**
 * Sends a formatted event reminder (including date, location, and personal ticket code)
 * to every volunteer registered for an event via EventController / CommunicationService.
 * Returns isUndoable() = false because sent reminders cannot be unsent, while still
 * recording an audit trail entry in audit_logs.
 */
public class SendEventReminderCommand implements Command {
    private final EventController eventController;
    private final int eventId;
    private final String eventTitle;
    private final String channel;
    private int deliveredCount;

    public SendEventReminderCommand(EventController eventController, Event event, String channel) {
        this(eventController, Objects.requireNonNull(event, "Event is required.").getId(),
                event.getTitle(), channel);
    }

    public SendEventReminderCommand(EventController eventController, int eventId, String eventTitle, String channel) {
        this.eventController = Objects.requireNonNull(eventController, "EventController is required.");
        this.eventId = eventId;
        this.eventTitle = eventTitle == null ? "" : eventTitle;
        this.channel = (channel == null || channel.isBlank()) ? "IN_APP" : channel.trim().toUpperCase();
    }

    @Override
    public void execute() {
        this.deliveredCount = eventController.sendEventReminder(eventId, channel);
    }

    @Override
    public void undo() {
        throw new UnsupportedOperationException("Event reminders cannot be undone once sent.");
    }

    @Override
    public boolean isUndoable() {
        return false;
    }

    public int getDeliveredCount() {
        return deliveredCount;
    }

    @Override
    public String getName() {
        return "SendEventReminder";
    }

    @Override
    public String getDescription() {
        String target = eventTitle.isBlank() ? "event #" + eventId : "event #" + eventId + " (\"" + eventTitle + "\")";
        return "Sent " + channel + " reminder for " + target + " (" + deliveredCount + " attendee(s))";
    }
}
