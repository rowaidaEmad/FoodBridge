package foodbridge.models.operations;

import java.time.LocalDateTime;

/**
 * Core domain. Sent to one User (recipientId).
 * Stored in notifications.status as PENDING (unread) or READ.
 * Phase 2 (Communication): channel (IN_APP, EMAIL, SMS, SOCIAL), subject, deliveryStatus (SENT / FAILED)
 * and externalReference (the gateway's id, e.g. SMTP-3) record how the message was delivered.
 */
public class Notification {
    public static final String PENDING = "PENDING";
    public static final String READ = "READ";

    private int id;
    private int recipientId;
    private String message;
    private boolean read;
    private LocalDateTime createdAt;
    private String channel = "IN_APP";
    private String subject;
    private String deliveryStatus = "SENT";
    private String externalReference;

    public Notification() {
    }

    public Notification(int recipientId, String message) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Message is required");
        }
        this.recipientId = recipientId;
        this.message = message;
        this.createdAt = LocalDateTime.now();
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getRecipientId() {
        return recipientId;
    }

    public void setRecipientId(int recipientId) {
        this.recipientId = recipientId;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getDeliveryStatus() {
        return deliveryStatus;
    }

    public void setDeliveryStatus(String deliveryStatus) {
        this.deliveryStatus = deliveryStatus;
    }

    public String getExternalReference() {
        return externalReference;
    }

    public void setExternalReference(String externalReference) {
        this.externalReference = externalReference;
    }

    public void markAsRead() {
        this.read = true;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }
}
