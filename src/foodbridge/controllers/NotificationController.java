package foodbridge.controllers;

import java.util.List;
import java.util.Set;

import foodbridge.models.operations.Event;
import foodbridge.models.operations.Notification;
import foodbridge.patterns.adapter.DeliveryReceipt;
import foodbridge.repositories.EventRepository;
import foodbridge.repositories.NotificationRepository;
import foodbridge.services.CommunicationService;

/**
 * A user's notifications, plus admin broadcasts through CommunicationService (Email / SMS / In-App / Social).
 */
public class NotificationController {
    /** Use as role (every role) or as channel (IN_APP, EMAIL and SMS together). */
    public static final String ALL = "ALL";
    private static final List<String> ROLES = List.of("DONOR", "VOLUNTEER", "BENEFICIARY");
    private static final List<String> PERSONAL_CHANNELS = List.of("IN_APP", "EMAIL", "SMS");

    private NotificationRepository notificationRepository;
    private CommunicationService communicationService;
    private EventRepository eventRepository;

    public NotificationController() {
        notificationRepository = new NotificationRepository();
        communicationService = new CommunicationService();
        eventRepository = new EventRepository();
    }

    public List<Notification> listForUser(int userId) {
        return notificationRepository.findByRecipient(userId);
    }

    public void markAsRead(int notificationId) {
        Notification notification = notificationRepository.findById(notificationId);
        if (notification == null) {
            throw new IllegalArgumentException("No notification with id " + notificationId);
        }
        notification.markAsRead();
        notificationRepository.update(notification);
    }

    /** Returns how many notifications changed. */
    public int markAllAsRead(int userId) {
        return notificationRepository.markAllAsRead(userId);
    }

    public int unreadCount(int userId) {
        return notificationRepository.countUnread(userId);
    }

    /**
     * role: DONOR, VOLUNTEER, BENEFICIARY or ALL; channel: a channel name or ALL (IN_APP + EMAIL + SMS).
     * Returns how many messages were sent (one person on three channels counts three).
     */
    public int broadcast(String role, String subject, String body, String channel) {
        int sent = 0;
        for (String r : isAll(role) ? ROLES : List.of(role)) {
            for (String c : channels(channel)) {
                sent += communicationService.broadcastByRole(r, subject, body, c);
            }
        }
        return sent;
    }

    /** Standard reminder to the event's registered volunteers. Returns how many were sent. */
    public int sendEventReminder(int eventId, String channel) {
        int sent = 0;
        for (String c : channels(channel)) {
            sent += communicationService.sendEventReminder(eventId, c);
        }
        return sent;
    }

    /** Custom message to the event's registered volunteers. Returns how many were sent. */
    public int notifyEventVolunteers(int eventId, String subject, String body, String channel) {
        int sent = 0;
        for (String c : channels(channel)) {
            sent += communicationService.notifyEventVolunteers(eventId, subject, body, c);
        }
        return sent;
    }

    public DeliveryReceipt postToSocial(int adminId, String subject, String body) {
        return communicationService.publishSocialOutreach(adminId, subject, body);
    }

    public List<Notification> deliveryLog() {
        return communicationService.deliveryLog();
    }

    public Set<String> availableChannels() {
        return communicationService.availableChannels();
    }

    private static boolean isAll(String value) {
        return value != null && ALL.equalsIgnoreCase(value.trim());
    }

    private static List<String> channels(String channel) {
        return isAll(channel) ? PERSONAL_CHANNELS : List.of(channel);
    }

    /** Events for the broadcast screen's event list. */
    public List<Event> listEvents() {
        return eventRepository.findAll();
    }
}
