package foodbridge.patterns.adapter;

// Adapter pattern - Target
/**
 * ADAPTER - Target. The one interface CommunicationService (the Client) talks to.
 * Channel names: IN_APP, EMAIL, SMS, SOCIAL.
 */
public interface NotificationChannel {
    String IN_APP = "IN_APP";
    String EMAIL = "EMAIL";
    String SMS = "SMS";
    String SOCIAL = "SOCIAL";

    String channelName();

    /** Never throws for a missing or invalid contact: returns a FAILED receipt instead. */
    DeliveryReceipt send(NotificationMessage msg);
}
