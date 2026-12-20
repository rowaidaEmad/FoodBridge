package foodbridge.patterns.adapter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Adapter pattern - Adapter
/**
 * ADAPTER (object adapter). Makes SocialMediaSdk look like a NotificationChannel:
 * posts publicly as @FoodBridgeEG with #FoodBridge #Donate plus one hashtag made from the subject,
 * and maps the SDK's response map to a DeliveryReceipt.
 */
public class SocialMediaAdapter implements NotificationChannel {
    public static final String HANDLE = "@FoodBridgeEG";

    private final SocialMediaSdk sdk;

    public SocialMediaAdapter() {
        this(new SocialMediaSdk());
    }

    public SocialMediaAdapter(SocialMediaSdk sdk) {
        if (sdk == null) {
            throw new IllegalArgumentException("Social media SDK is required");
        }
        this.sdk = sdk;
    }

    @Override
    public String channelName() {
        return SOCIAL;
    }

    @Override
    public DeliveryReceipt send(NotificationMessage msg) {
        int userId = msg.getRecipientUserId();
        List<String> hashtags = hashtags(msg.getSubject());
        Map<String, String> response;
        try {
            response = sdk.createPublicPost(HANDLE, msg.getSubjectAndBody(), hashtags);
        } catch (RuntimeException e) {
            return DeliveryReceipt.failed(SOCIAL, userId, e.getMessage());
        }
        if (response == null || !"PUBLISHED".equals(response.get("state")) || response.get("post_id") == null) {
            String error = response == null ? "No response" : response.getOrDefault("error", "Post rejected");
            return DeliveryReceipt.failed(SOCIAL, userId, error);
        }
        return DeliveryReceipt.sent(SOCIAL, userId, response.get("post_id"),
                response.get("url") + " " + String.join(" ", hashtags));
    }

    /** #FoodBridge #Donate, plus the subject in CamelCase ("Ramadan food drive" -> #RamadanFoodDrive). */
    static List<String> hashtags(String subject) {
        List<String> tags = new ArrayList<>(List.of("#FoodBridge", "#Donate"));
        StringBuilder fromSubject = new StringBuilder();
        if (subject != null) {
            for (String word : subject.split("[^\\p{L}\\p{N}]+")) {
                if (!word.isEmpty()) {
                    fromSubject.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
                }
            }
        }
        String tag = "#" + (fromSubject.length() > 30 ? fromSubject.substring(0, 30) : fromSubject);
        if (tag.length() > 1 && !tags.contains(tag)) {
            tags.add(tag);
        }
        return tags;
    }
}
