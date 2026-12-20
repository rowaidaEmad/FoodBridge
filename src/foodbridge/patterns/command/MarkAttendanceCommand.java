package foodbridge.patterns.command;

import java.util.Objects;

import foodbridge.controllers.EventController;
import foodbridge.models.operations.EventRegistration;

// Command pattern - ConcreteCommand
/**
 * Records volunteer attendance (and event hours) via EventController, capturing the
 * prior attendance status so undo() transactionally restores both status and hours.
 */
public class MarkAttendanceCommand implements Command {
    private final EventController eventController;
    private final int registrationId;
    private final String newStatus;
    private final double hours;
    private String previousStatus;
    private double creditedHours;
    private String volunteerName;

    public MarkAttendanceCommand(EventController eventController, int registrationId, String newStatus, double hours) {
        this.eventController = Objects.requireNonNull(eventController, "EventController is required.");
        this.registrationId = registrationId;
        this.newStatus = Objects.requireNonNull(newStatus, "Attendance status is required.");
        this.hours = hours;
    }

    @Override
    public void execute() {
        EventRegistration current = eventController.getRegistration(registrationId);
        if (EventRegistration.ATTENDED.equals(current.getAttendanceStatus())) {
            throw new IllegalStateException("Registration #" + registrationId + " is already marked attended.");
        }
        this.previousStatus = current.getAttendanceStatus();
        this.volunteerName = current.getVolunteer() != null ? current.getVolunteer().getName() : "";
        eventController.markAttendance(registrationId, newStatus, hours);
        this.creditedHours = EventRegistration.ATTENDED.equals(newStatus) ? hours : 0;
    }

    @Override
    public void undo() {
        if (previousStatus == null) {
            throw new IllegalStateException("Cannot undo attendance before it has executed.");
        }
        eventController.revertAttendance(registrationId, previousStatus, creditedHours);
    }

    @Override
    public String getName() {
        return "MarkAttendance";
    }

    @Override
    public String getDescription() {
        String who = (volunteerName == null || volunteerName.isBlank())
                ? "registration #" + registrationId
                : volunteerName + " (reg #" + registrationId + ")";
        return EventRegistration.ATTENDED.equals(newStatus)
                ? "Marked " + who + " " + newStatus + " (+" + hours + "h)"
                : "Marked " + who + " " + newStatus;
    }
}
