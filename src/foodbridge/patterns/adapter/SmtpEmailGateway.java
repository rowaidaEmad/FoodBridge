package foodbridge.patterns.adapter;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

// Adapter pattern - Adaptee
/**
 * ADAPTEE (simulated third-party SMTP library). Works offline: prints the mail instead of sending it.
 * Its API does not match NotificationChannel: String in, String message id out, throws on a bad address.
 */
public class SmtpEmailGateway {
    private static final Pattern ADDRESS = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);

    /** Returns the SMTP message id, e.g. "SMTP-7". */
    public String transmitMail(String recipientAddress, String mailSubject, String htmlBody, boolean highPriority) {
        if (recipientAddress == null || !ADDRESS.matcher(recipientAddress).matches()) {
            throw new IllegalArgumentException("SMTP 550: invalid recipient address " + recipientAddress);
        }
        String id = "SMTP-" + NEXT_ID.getAndIncrement();
        System.out.println("[SMTP] " + id + (highPriority ? " (high priority)" : "") + " to " + recipientAddress
                + " | " + mailSubject + " | " + htmlBody);
        return id;
    }
}
