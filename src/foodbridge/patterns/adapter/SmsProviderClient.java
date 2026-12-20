package foodbridge.patterns.adapter;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

// Adapter pattern - Adaptee
/**
 * ADAPTEE (simulated SMS provider SDK). Works offline: prints the SMS instead of sending it.
 * Its API does not match NotificationChannel: E.164 phone + raw bytes in, HTTP-like status code out.
 */
public class SmsProviderClient {
    public static final int ACCEPTED = 202;
    public static final int BAD_NUMBER = 400;
    public static final int PAYLOAD_TOO_LARGE = 413;
    public static final int MAX_PAYLOAD_BYTES = 160;

    private static final Pattern E164 = Pattern.compile("^\\+[1-9]\\d{7,14}$");

    public int pushSms(String e164Phone, byte[] utf8Payload) {
        if (e164Phone == null || !E164.matcher(e164Phone).matches()) {
            System.out.println("[SMS] 400 bad number: " + e164Phone);
            return BAD_NUMBER;
        }
        if (utf8Payload == null || utf8Payload.length == 0 || utf8Payload.length > MAX_PAYLOAD_BYTES) {
            System.out.println("[SMS] 413 payload size " + (utf8Payload == null ? 0 : utf8Payload.length));
            return PAYLOAD_TOO_LARGE;
        }
        System.out.println("[SMS] 202 to " + e164Phone + " | " + new String(utf8Payload, StandardCharsets.UTF_8));
        return ACCEPTED;
    }
}
