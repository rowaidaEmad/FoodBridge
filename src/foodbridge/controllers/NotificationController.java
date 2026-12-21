package foodbridge.controllers;

import java.util.List;
import java.util.Set;

import foodbridge.models.enums.AdminPermission;
import foodbridge.models.operations.Event;
import foodbridge.models.operations.Notification;
import foodbridge.patterns.adapter.DeliveryReceipt;
import foodbridge.patterns.proxy.AccessGuard;
import foodbridge.patterns.proxy.remote.AdminOperationsFactory;
import foodbridge.repositories.EventRepository;
import foodbridge.repositories.NotificationRepository;
import foodbridge.services.CommunicationService;

/**
 * A user's notifications, plus admin broadcasts through CommunicationService (Email / SMS / In-App / Social).
 * User inbox methods require the matching logged-in user (or an admin with SEND_BROADCASTS);
 * broadcast/outreach/delivery-log methods require SEND_BROADCASTS via AccessGuard.
 */
public class NotificationController {
    /** Use as role (every role) or as channel (IN_APP, EMAIL and SMS together). */
    public static final String ALL = "ALL";
    private static final List<String> ROLES = List.of("DONOR", "VOLUNTEER", "BENEFICIARY");
    private static final List<String> PERSONAL_CHANNELS = List.of("IN_APP", "EMAIL", "SMS");

    private final AccessGuard guard;
    private final NotificationRepository notificationRepository;
    private final CommunicationService communicationService;
    private final EventRepository eventRepository;

    public NotificationController(AuthController authController) {
        this.guard = new AccessGuard(authController, AdminOperationsFactory.create());
        this.notificationRepository = new NotificationRepository();
        this.communicationService = new CommunicationService();
        this.eventRepository = new EventRepository();
    }

    public List<Notification> listForUser(int userId) {
        guard.requireSelfOrAdminPermission(userId, AdminPermission.SEND_BROADCASTS);
        return notificationRepository.findByRecipient(userId);
    }

    public void markAsRead(int notificationId) {
        Notification notification = notificationRepository.findById(notificationId);
        if (notification == null) {
            throw new IllegalArgumentException("No notification with id " + notificationId);
        }
        guard.requireSelfOrAdminPermission(notification.getRecipientId(), AdminPermission.SEND_BROADCASTS);
        notification.markAsRead();
        notificationRepository.update(notification);
    }

    /** Returns how many notifications changed. */
    public int markAllAsRead(int userId) {
        guard.requireSelfOrAdminPermission(userId, AdminPermission.SEND_BROADCASTS);
        return notificationRepository.markAllAsRead(userId);
    }

    public int unreadCount(int userId) {
        guard.requireSelfOrAdminPermission(userId, AdminPermission.SEND_BROADCASTS);
        return notificationRepository.countUnread(userId);
    }

    /**
     * role: DONOR, VOLUNTEER, BENEFICIARY or ALL; channel: a channel name or ALL (IN_APP + EMAIL + SMS).
     * Returns how many messages were sent (one person on three channels counts three).
     */
    public int broadcast(String role, String subject, String body, String channel) {
        guard.requireAdminPermission(AdminPermission.SEND_BROADCASTS);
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
        guard.requireAdminPermission(AdminPermission.SEND_BROADCASTS, AdminPermission.MANAGE_EVENTS);
        int sent = 0;
        for (String c : channels(channel)) {
            sent += communicationService.sendEventReminder(eventId, c);
        }
        return sent;
    }

    /** Custom message to the event's registered volunteers. Returns how many were sent. */
    public int notifyEventVolunteers(int eventId, String subject, String body, String channel) {
        guard.requireAdminPermission(AdminPermission.SEND_BROADCASTS, AdminPermission.MANAGE_EVENTS);
        int sent = 0;
        for (String c : channels(channel)) {
            sent += communicationService.notifyEventVolunteers(eventId, subject, body, c);
        }
        return sent;
    }

    public DeliveryReceipt postToSocial(int adminId, String subject, String body) {
        guard.requireAdminPermission(AdminPermission.SEND_BROADCASTS);
        return communicationService.publishSocialOutreach(adminId, subject, body);
    }

    public List<Notification> deliveryLog() {
        guard.requireAdminPermission(AdminPermission.SEND_BROADCASTS);
        return communicationService.deliveryLog();
    }

    public Set<String> availableChannels() {
        guard.requireActiveUser();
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
        guard.requireAdminPermission(AdminPermission.SEND_BROADCASTS);
        return eventRepository.findAll();
    }
}
