package foodbridge.models.operations;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;

import foodbridge.models.users.Volunteer;

/**
 * Core domain. A Volunteer registered for an Event, carrying a unique event ticket code.
 */
public class EventRegistration {
    public static final String REGISTERED = "REGISTERED";
    public static final String ATTENDED = "ATTENDED";
    public static final String ABSENT = "ABSENT";
    private static final Set<String> VALID_STATUSES = Set.of(REGISTERED, ATTENDED, ABSENT);
    private static final DateTimeFormatter TICKET_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private int id;
    private Event event;
    private Volunteer volunteer;
    private LocalDateTime registeredAt;
    private String attendanceStatus = REGISTERED;
    private String ticketCode;

    public EventRegistration() {
    }

    public EventRegistration(Event event, Volunteer volunteer) {
        if (event == null || volunteer == null) {
            throw new IllegalArgumentException("Event and volunteer are required");
        }
        this.event = event;
        this.volunteer = volunteer;
        this.registeredAt = LocalDateTime.now();
    }

    public void updateAttendance(String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase();
        if (!VALID_STATUSES.contains(normalized)) {
            throw new IllegalArgumentException("Unknown attendance status: " + status);
        }
        this.attendanceStatus = normalized;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Event getEvent() {
        return event;
    }

    public void setEvent(Event event) {
        this.event = event;
    }

    public Volunteer getVolunteer() {
        return volunteer;
    }

    public void setVolunteer(Volunteer volunteer) {
        this.volunteer = volunteer;
    }

    public LocalDateTime getRegisteredAt() {
        return registeredAt;
    }

    public void setRegisteredAt(LocalDateTime registeredAt) {
        this.registeredAt = registeredAt;
    }

    public String getAttendanceStatus() {
        return attendanceStatus;
    }

    public String getTicketCode() {
        return ticketCode;
    }

    public void setTicketCode(String ticketCode) {
        this.ticketCode = (ticketCode == null || ticketCode.isBlank()) ? null : ticketCode.trim().toUpperCase();
    }

    /** Generates a unique, human-readable ticket code for an event registration. */
    public static String generateTicketCode(int eventId, int volunteerId) {
        String token = UUID.randomUUID().toString().replace("-", "").substring(0, 4).toUpperCase();
        return "TKT-E" + eventId + "-V" + volunteerId + "-" + token;
    }

    /** Formats a printable attendee event pass with ticket code and event details. */
    public String formatTicket() {
        StringBuilder sb = new StringBuilder();
        sb.append("========================================\n");
        sb.append("         FOODBRIDGE EVENT TICKET        \n");
        sb.append("========================================\n");
        sb.append("Ticket Code : ").append(ticketCode != null ? ticketCode : "N/A").append('\n');
        sb.append("Event       : ").append(event != null ? event.getTitle() : "N/A").append('\n');
        if (event != null && event.getType() != null) {
            sb.append("Type        : ").append(event.getType().getName()).append('\n');
        }
        if (event != null && event.getDate() != null) {
            sb.append("Date & Time : ").append(event.getDate().format(TICKET_TIME)).append('\n');
        }
        if (event != null && event.getLocation() != null && !event.getLocation().isBlank()) {
            sb.append("Location    : ").append(event.getLocation()).append('\n');
        }
        if (volunteer != null && volunteer.getName() != null) {
            sb.append("Attendee    : ").append(volunteer.getName()).append(" (#").append(volunteer.getId()).append(")\n");
        }
        if (registeredAt != null) {
            sb.append("Issued At   : ").append(registeredAt.format(TICKET_TIME)).append('\n');
        }
        sb.append("Event Status: ").append(event != null ? event.getStatus() : "N/A").append('\n');
        sb.append("Check-in    : ").append(attendanceStatus).append('\n');
        sb.append("========================================\n");
        sb.append("Present this ticket code at check-in.");
        return sb.toString();
    }
}
