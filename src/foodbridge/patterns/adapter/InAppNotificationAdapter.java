package foodbridge.patterns.adapter;

import foodbridge.models.operations.Notification;
import foodbridge.repositories.NotificationRepository;

// Adapter pattern - Adapter
/**
 * ADAPTER (object adapter). Makes the Phase 1 in-app system (NotificationRepository) look like a
 * NotificationChannel: saves a Notification the user sees in the Notifications screen, returns "NOTIF-<id>".
 */
public class InAppNotificationAdapter implements NotificationChannel {
    private final NotificationRepository repository;

    public InAppNotificationAdapter() {
        this(new NotificationRepository());
    }

    public InAppNotificationAdapter(NotificationRepository repository) {
        if (repository == null) {
            throw new IllegalArgumentException("Notification repository is required");
        }
        this.repository = repository;
    }

    @Override
    public String channelName() {
        return IN_APP;
    }

    @Override
    public DeliveryReceipt send(NotificationMessage msg) {
        int userId = msg.getRecipientUserId();
        if (userId <= 0) {
            return DeliveryReceipt.failed(IN_APP, userId, "In-app notifications need a registered user");
        }
        Notification notification = new Notification(userId, msg.getSubjectAndBody());
        notification.setSubject(msg.getSubject().isEmpty() ? null : msg.getSubject());
        try {
            repository.add(notification);
        } catch (RuntimeException e) {
            return DeliveryReceipt.failed(IN_APP, userId, e.getMessage());
        }
        return DeliveryReceipt.sent(IN_APP, userId, "NOTIF-" + notification.getId(), "Saved to the user's inbox");
    }
}
