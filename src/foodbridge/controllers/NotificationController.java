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

    /** role: DONOR, VOLUNTEER or BENEFICIARY. Returns how many were sent. */
    public int broadcast(String role, String subject, String body, String channel) {
        return communicationService.broadcastByRole(role, subject, body, channel);
    }

    /** Standard reminder to the event's registered volunteers. Returns how many were sent. */
    public int sendEventReminder(int eventId, String channel) {
        return communicationService.sendEventReminder(eventId, channel);
    }

    /** Custom message to the event's registered volunteers. Returns how many were sent. */
    public int notifyEventVolunteers(int eventId, String subject, String body, String channel) {
        return communicationService.notifyEventVolunteers(eventId, subject, body, channel);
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

    /** Events for the broadcast screen's event list. */
    public List<Event> listEvents() {
        return eventRepository.findAll();
    }
}
