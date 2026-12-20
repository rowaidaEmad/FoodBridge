package foodbridge.patterns.adapter;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

// Adapter pattern - Adapter
/**
 * ADAPTER (object adapter). Makes SmsProviderClient look like a NotificationChannel:
 * converts Egyptian numbers (01012345678 -> +201012345678), builds "subject: body", cuts it to 160 characters
 * (and 160 UTF-8 bytes) and maps the provider's status code to a DeliveryReceipt.
 */
public class SmsNotificationAdapter implements NotificationChannel {
    public static final int MAX_LENGTH = 160;
    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);

    private final SmsProviderClient client;

    public SmsNotificationAdapter() {
        this(new SmsProviderClient());
    }

    public SmsNotificationAdapter(SmsProviderClient client) {
        if (client == null) {
            throw new IllegalArgumentException("SMS client is required");
        }
        this.client = client;
    }

    @Override
    public String channelName() {
        return SMS;
    }

    @Override
    public DeliveryReceipt send(NotificationMessage msg) {
        int userId = msg.getRecipientUserId();
        String phone = toE164(msg.getRecipientPhone());
        if (phone == null) {
            return DeliveryReceipt.failed(SMS, userId, "No phone number on file");
        }
        byte[] payload = shorten(msg.getSubjectAndBody()).getBytes(StandardCharsets.UTF_8);
        int code;
        try {
            code = client.pushSms(phone, payload);
        } catch (RuntimeException e) {
            return DeliveryReceipt.failed(SMS, userId, e.getMessage());
        }
        return switch (code) {
            case SmsProviderClient.ACCEPTED ->
                DeliveryReceipt.sent(SMS, userId, "SMS-" + NEXT_ID.getAndIncrement(), "Accepted for " + phone);
            case SmsProviderClient.BAD_NUMBER -> DeliveryReceipt.failed(SMS, userId, "Invalid phone number: " + phone);
            case SmsProviderClient.PAYLOAD_TOO_LARGE -> DeliveryReceipt.failed(SMS, userId, "Message too long");
            default -> DeliveryReceipt.failed(SMS, userId, "Provider error " + code);
        };
    }

    /** 01012345678 -> +201012345678; 00... -> +...; anything else is passed on as typed. Null when blank. */
    public static String toE164(String phone) {
        if (phone == null) {
            return null;
        }
        String digits = phone.replaceAll("[\\s()-]", "");
        if (digits.isEmpty()) {
            return null;
        }
        if (digits.startsWith("+")) {
            return digits;
        }
        if (digits.startsWith("00")) {
            return "+" + digits.substring(2);
        }
        if (digits.startsWith("01") && digits.length() == 11) {
            return "+20" + digits.substring(1);
        }
        if (digits.startsWith("20") && digits.length() == 12) {
            return "+" + digits;
        }
        return digits;
    }

    /** At most 160 characters and 160 UTF-8 bytes (Arabic letters take 2 bytes each). */
    static String shorten(String text) {
        String cut = text.length() > MAX_LENGTH ? text.substring(0, MAX_LENGTH) : text;
        while (cut.getBytes(StandardCharsets.UTF_8).length > SmsProviderClient.MAX_PAYLOAD_BYTES) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut;
    }
}
