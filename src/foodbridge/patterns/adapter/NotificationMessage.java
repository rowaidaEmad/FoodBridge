package foodbridge.patterns.adapter;

/**
 * What to deliver and to whom. recipientUserId is 0 for a public social post.
 * Contact fields may be null; the adapter that needs one returns a FAILED receipt.
 */
public class NotificationMessage {
    private final int recipientUserId;
    private final String recipientName;
    private final String recipientEmail;
    private final String recipientPhone;
    private final String subject;
    private final String body;

    public NotificationMessage(int recipientUserId, String recipientName, String recipientEmail,
            String recipientPhone, String subject, String body) {
        if (body == null || body.isBlank()) {
            throw new IllegalArgumentException("Message body is required");
        }
        this.recipientUserId = recipientUserId;
        this.recipientName = recipientName;
        this.recipientEmail = recipientEmail;
        this.recipientPhone = recipientPhone;
        this.subject = subject == null ? "" : subject.trim();
        this.body = body.trim();
    }

    public int getRecipientUserId() {
        return recipientUserId;
    }

    public String getRecipientName() {
        return recipientName;
    }

    public String getRecipientEmail() {
        return recipientEmail;
    }

    public String getRecipientPhone() {
        return recipientPhone;
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    /** "subject: body", or just the body when there is no subject. */
    public String getSubjectAndBody() {
        return subject.isEmpty() ? body : subject + ": " + body;
    }
}
