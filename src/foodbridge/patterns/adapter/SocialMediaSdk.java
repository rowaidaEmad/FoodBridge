package foodbridge.patterns.adapter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

// Adapter pattern - Adaptee
/**
 * ADAPTEE (simulated social media SDK). Works offline: prints the post instead of publishing it.
 * Its API does not match NotificationChannel: handle + text + hashtags in, a key/value map out
 * (post_id, url, state; state is PUBLISHED or REJECTED with an error key).
 */
public class SocialMediaSdk {
    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);

    public Map<String, String> createPublicPost(String platformHandle, String postText, List<String> hashtags) {
        Map<String, String> response = new LinkedHashMap<>();
        if (platformHandle == null || !platformHandle.startsWith("@") || postText == null || postText.isBlank()) {
            response.put("state", "REJECTED");
            response.put("error", "A handle starting with @ and post text are required");
            return response;
        }
        String postId = "POST-" + NEXT_ID.getAndIncrement();
        String tags = hashtags == null ? "" : String.join(" ", hashtags);
        response.put("post_id", postId);
        response.put("url", "https://social.example/" + platformHandle.substring(1) + "/posts/" + postId);
        response.put("state", "PUBLISHED");
        response.put("hashtags", tags);
        System.out.println("[SOCIAL] " + platformHandle + " " + postId + " | " + postText + " " + tags);
        return response;
    }
}
