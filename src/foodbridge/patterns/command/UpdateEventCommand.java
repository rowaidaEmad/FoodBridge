package foodbridge.patterns.command;

import java.util.Objects;

import foodbridge.controllers.EventController;
import foodbridge.models.operations.Event;

// command pattern - concrete update command

public class UpdateEventCommand implements Command {
    private final EventController eventController;
    private final int eventId;
    private final Event newData;
    private Event previousSnapshot;

    public UpdateEventCommand(EventController eventController, int eventId, Event newData) {
        this.eventController = Objects.requireNonNull(eventController, "EventController is required.");
        this.eventId = eventId;
        this.newData = copy(Objects.requireNonNull(newData, "Updated event data is required."));
    }

    @Override
    public void execute() {
        Event current = eventController.getEvent(eventId);
        if (current.isCancelled()){
            throw new IllegalStateException("Cancelled events cannot be updated.");
        }
        this.previousSnapshot = copy(current);
        eventController.updateEvent(eventId, copy(newData));
    }

    @Override
    public void undo() {
        if (previousSnapshot == null) {
            throw new IllegalStateException("Cannot undo update before it has executed.");
        }
        eventController.updateEvent(eventId, copy(previousSnapshot));
    }

    @Override
    public String getName() {
        return "UpdateEvent";
    }

    @Override
    public String getDescription() {
        return "Updated event #" + eventId + " (\"" + newData.getTitle() + "\")";
    }

    private static Event copy(Event source) {
        Event clone = new Event();
        clone.setId(source.getId());
        clone.setTitle(source.getTitle());
        clone.setDescription(source.getDescription());
        clone.setDate(source.getDate());
        clone.setLocation(source.getLocation());
        clone.setType(source.getType());
        clone.setRequiredSkill(source.getRequiredSkill());
        clone.setStatus(source.getStatus());
        clone.setCapacity(source.getCapacity());
        return clone;
    }
}
