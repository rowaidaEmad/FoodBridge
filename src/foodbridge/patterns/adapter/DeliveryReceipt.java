package foodbridge.patterns.adapter;

/**
 * Result of one NotificationChannel.send(): the common answer every Adapter maps its vendor's reply to.
 */
public class DeliveryReceipt {
    public static final String SENT = "SENT";
    public static final String FAILED = "FAILED";

    private final String channel;
    private final int recipientUserId;
    private final String status;
    private final String externalReference;
    private final String detail;

    private DeliveryReceipt(String channel, int recipientUserId, String status, String externalReference,
            String detail) {
        this.channel = channel;
        this.recipientUserId = recipientUserId;
        this.status = status;
        this.externalReference = externalReference;
        this.detail = detail;
    }

    public static DeliveryReceipt sent(String channel, int recipientUserId, String externalReference, String detail) {
        return new DeliveryReceipt(channel, recipientUserId, SENT, externalReference, detail);
    }

    public static DeliveryReceipt failed(String channel, int recipientUserId, String detail) {
        return new DeliveryReceipt(channel, recipientUserId, FAILED, null, detail);
    }

    public boolean isSent() {
        return SENT.equals(status);
    }

    public String getChannel() {
        return channel;
    }

    public int getRecipientUserId() {
        return recipientUserId;
    }

    public String getStatus() {
        return status;
    }

    public String getExternalReference() {
        return externalReference;
    }

    public String getDetail() {
        return detail;
    }

    @Override
    public String toString() {
        return channel + " -> user " + recipientUserId + ": " + status
                + (externalReference == null ? "" : " [" + externalReference + "]")
                + (detail == null ? "" : " (" + detail + ")");
    }
}
