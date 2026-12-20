package foodbridge.patterns.adapter;

import java.util.regex.Pattern;

// Adapter pattern - Adapter
/**
 * ADAPTER (object adapter). Makes SmtpEmailGateway look like a NotificationChannel:
 * validates the address, wraps the body in simple HTML and maps the SMTP message id to a DeliveryReceipt.
 */
public class EmailNotificationAdapter implements NotificationChannel {
    private static final Pattern ADDRESS = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final SmtpEmailGateway gateway;

    public EmailNotificationAdapter() {
        this(new SmtpEmailGateway());
    }

    public EmailNotificationAdapter(SmtpEmailGateway gateway) {
        if (gateway == null) {
            throw new IllegalArgumentException("SMTP gateway is required");
        }
        this.gateway = gateway;
    }

    @Override
    public String channelName() {
        return EMAIL;
    }

    @Override
    public DeliveryReceipt send(NotificationMessage msg) {
        int userId = msg.getRecipientUserId();
        String address = msg.getRecipientEmail() == null ? null : msg.getRecipientEmail().trim();
        if (address == null || address.isEmpty()) {
            return DeliveryReceipt.failed(EMAIL, userId, "No email address on file");
        }
        if (!ADDRESS.matcher(address).matches()) {
            return DeliveryReceipt.failed(EMAIL, userId, "Invalid email address: " + address);
        }
        String subject = msg.getSubject().isEmpty() ? "FoodBridge notification" : msg.getSubject();
        boolean urgent = subject.toLowerCase().contains("urgent");
        try {
            String messageId = gateway.transmitMail(address, subject, toHtml(msg), urgent);
            return DeliveryReceipt.sent(EMAIL, userId, messageId, "Mailed to " + address);
        } catch (RuntimeException e) {
            return DeliveryReceipt.failed(EMAIL, userId, e.getMessage());
        }
    }

    private static String toHtml(NotificationMessage msg) {
        String name = msg.getRecipientName() == null || msg.getRecipientName().isBlank()
                ? "there" : escape(msg.getRecipientName());
        return "<html><body><p>Hello " + name + ",</p><p>"
                + escape(msg.getBody()).replace("\n", "<br>")
                + "</p><p>- The FoodBridge team</p></body></html>";
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
