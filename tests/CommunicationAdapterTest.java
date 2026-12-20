import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import foodbridge.models.operations.Event;
import foodbridge.models.operations.EventRegistration;
import foodbridge.models.operations.Notification;
import foodbridge.models.users.Donor;
import foodbridge.models.users.User;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.adapter.*;
import foodbridge.repositories.EventRegistrationRepository;
import foodbridge.repositories.NotificationRepository;
import foodbridge.repositories.UserRepository;
import foodbridge.services.CommunicationService;

/** Standalone checks for the Adapter pattern (H-05); no database or external test library required. */
public class CommunicationAdapterTest {
    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    /** Records what the SMS adapter hands to the vendor client. */
    static class RecordingSmsClient extends SmsProviderClient {
        String phone;
        byte[] payload;

        @Override
        public int pushSms(String e164Phone, byte[] utf8Payload) {
            phone = e164Phone;
            payload = utf8Payload;
            return super.pushSms(e164Phone, utf8Payload);
        }
    }

    /** Fake channel: records messages; fails for user 2 and throws for user 3. */
    static class FakeChannel implements NotificationChannel {
        final String name;
        final List<NotificationMessage> received = new ArrayList<>();

        FakeChannel(String name) { this.name = name; }

        @Override public String channelName() { return name; }

        @Override
        public DeliveryReceipt send(NotificationMessage msg) {
            received.add(msg);
            if (msg.getRecipientUserId() == 3) throw new IllegalStateException("gateway down");
            if (msg.getRecipientUserId() == 2) return DeliveryReceipt.failed(name, 2, "no contact");
            return DeliveryReceipt.sent(name, msg.getRecipientUserId(), name + "-REF", "ok");
        }
    }

    static class FakeUsers extends UserRepository {
        final Map<Integer, User> users = new HashMap<>();
        @Override public User findById(int id) { return users.get(id); }
        @Override public List<User> findAll() { return new ArrayList<>(users.values()); }
    }

    static class FakeNotifications extends NotificationRepository {
        final List<Notification> saved = new ArrayList<>();
        @Override public void add(Notification n) { n.setId(saved.size() + 1); saved.add(n); }
    }

    static class FakeRegistrations extends EventRegistrationRepository {
        final List<EventRegistration> registrations = new ArrayList<>();
        @Override public List<EventRegistration> findByEvent(int eventId) { return registrations; }
    }

    static <T extends User> T user(T u, int id, String email, String phone, boolean active) {
        u.setId(id);
        u.setName("User " + id);
        u.changeEmail(email);
        u.updateContactInfo(phone, null);
        u.setActive(active);
        return u;
    }

    static NotificationMessage msg(String email, String phone, String subject, String body) {
        return new NotificationMessage(7, "Test User", email, phone, subject, body);
    }

    public static void main(String[] args) {
        // EMAIL
        DeliveryReceipt mail = new EmailNotificationAdapter().send(msg("donor@example.com", null, "Thanks", "Hi"));
        check(mail.isSent() && mail.getExternalReference().startsWith("SMTP-"), "Valid email SENT with SMTP- ref");
        check("EMAIL".equals(mail.getChannel()) && mail.getRecipientUserId() == 7, "Email receipt fields");
        DeliveryReceipt noMail = new EmailNotificationAdapter().send(msg(null, null, "s", "b"));
        check(!noMail.isSent() && DeliveryReceipt.FAILED.equals(noMail.getStatus()), "Null email FAILED");
        DeliveryReceipt badMail = new EmailNotificationAdapter().send(msg("not-an-email", null, "s", "b"));
        check(!badMail.isSent() && badMail.getExternalReference() == null, "Invalid email FAILED without exception");

        // SMS
        RecordingSmsClient sms = new RecordingSmsClient();
        DeliveryReceipt text = new SmsNotificationAdapter(sms).send(msg(null, "01012345678", "Pickup", "Today"));
        check("+201012345678".equals(sms.phone), "010 number converted to +2010: " + sms.phone);
        check(text.isSent() && text.getExternalReference().startsWith("SMS-"), "SMS SENT");
        check("Pickup: Today".equals(new String(sms.payload, StandardCharsets.UTF_8)), "SMS is subject: body");
        DeliveryReceipt longText = new SmsNotificationAdapter(sms).send(msg(null, "01012345678", "", "x".repeat(300)));
        check(longText.isSent() && sms.payload.length == 160, "300-char SMS cut to 160, was " + sms.payload.length);
        new SmsNotificationAdapter(sms).send(msg(null, "01012345678", "", "\u0637".repeat(300)));
        check(sms.payload.length <= 160, "Arabic SMS fits in 160 bytes");
        check(!new SmsNotificationAdapter().send(msg(null, null, "s", "b")).isSent(), "Null phone FAILED");
        check(!new SmsNotificationAdapter().send(msg(null, "12", "s", "b")).isSent(), "Bad phone FAILED");

        // SOCIAL
        DeliveryReceipt post = new SocialMediaAdapter().send(
                new NotificationMessage(0, "Public", null, null, "Ramadan food drive", "Join us!"));
        check(post.isSent() && post.getExternalReference().startsWith("POST-"), "Social receipt carries post_id");
        check(post.getDetail().contains("#FoodBridge") && post.getDetail().contains("#RamadanFoodDrive"),
                "Social hashtags: " + post.getDetail());

        // IN_APP wraps the Phase 1 repository
        FakeNotifications inbox = new FakeNotifications();
        DeliveryReceipt inApp = new InAppNotificationAdapter(inbox).send(msg(null, null, "Hello", "World"));
        check(inApp.isSent() && "NOTIF-1".equals(inApp.getExternalReference()), "In-app NOTIF-<id>");
        check("Hello: World".equals(inbox.saved.get(0).getMessage())
                && "IN_APP".equals(inbox.saved.get(0).getChannel()), "In-app saved with defaults");
        check(!new InAppNotificationAdapter(inbox).send(
                new NotificationMessage(0, "Public", null, null, "", "x")).isSent(), "In-app needs a user");

        try {
            new NotificationMessage(1, "n", null, null, "s", " ");
            throw new AssertionError("Blank body accepted");
        } catch (IllegalArgumentException expected) { }

        // CommunicationService routes by channel name (fake channels, fake repositories)
        FakeUsers users = new FakeUsers();
        users.users.put(1, user(new Donor(), 1, "a@example.com", "01011111111", true));
        users.users.put(2, user(new Donor(), 2, null, null, true));
        users.users.put(3, user(new Donor(), 3, "c@example.com", null, true));
        users.users.put(4, user(new Donor(), 4, "d@example.com", null, false));
        users.users.put(5, user(new Volunteer(), 5, "v@example.com", null, true));
        FakeNotifications log = new FakeNotifications();
        FakeRegistrations registrations = new FakeRegistrations();
        CommunicationService service = new CommunicationService(users, registrations, log);
        FakeChannel email = new FakeChannel("EMAIL");
        FakeChannel inAppFake = new FakeChannel("IN_APP");
        service.register(email);
        service.register(inAppFake);
        check(service.availableChannels().containsAll(List.of("EMAIL", "IN_APP")), "Channels registered");

        DeliveryReceipt routed = service.notifyUser(1, "Subj", "Body", "email");
        check(routed.isSent() && email.received.size() == 1 && inAppFake.received.isEmpty(), "Routed to EMAIL");
        check(email.received.get(0).getRecipientEmail().equals("a@example.com"), "User contact passed on");
        check(log.saved.size() == 1 && "EMAIL".equals(log.saved.get(0).getChannel())
                && "EMAIL-REF".equals(log.saved.get(0).getExternalReference()), "Non-IN_APP delivery logged");
        service.notifyUser(1, "Subj", "Body", "IN_APP");
        check(inAppFake.received.size() == 1 && log.saved.size() == 1, "IN_APP routed and not double-logged");
        try {
            service.notifyUser(1, "s", "b", "FAX");
            throw new AssertionError("Unknown channel accepted");
        } catch (IllegalArgumentException expected) { }

        // Broadcast: active donors only; a FAILED (user 2) and a throwing (user 3) recipient do not stop the loop
        email.received.clear();
        int sent = service.broadcastByRole("DONOR", "News", "Hello donors", "EMAIL");
        check(sent == 1 && email.received.size() == 3, "Broadcast continued past failures: sent=" + sent);
        check(log.saved.stream().anyMatch(n -> n.getRecipientId() == 2 && "FAILED".equals(n.getDeliveryStatus())),
                "FAILED delivery logged");
        check(email.received.stream().noneMatch(m -> m.getRecipientUserId() == 4 || m.getRecipientUserId() == 5),
                "Inactive users and other roles skipped");

        // Event reminder through EventRegistrationRepository.findByEvent
        Event event = new Event();
        event.setId(9);
        event.setTitle("Food drive");
        registrations.registrations.add(new EventRegistration(event, (Volunteer) users.users.get(5)));
        email.received.clear();
        check(service.sendEventReminder(9, "EMAIL") == 1, "Event reminder sent");
        check(email.received.get(0).getSubject().equals("Reminder: Food drive"), "Reminder subject");

        // Social outreach is logged under the admin's id
        service.register(new SocialMediaAdapter());
        DeliveryReceipt outreach = service.publishSocialOutreach(42, "Eid", "Donate today");
        check(outreach.isSent() && log.saved.get(log.saved.size() - 1).getRecipientId() == 42, "Social logged by admin");

        // The default service exposes the four standard channels without touching the database
        check(new CommunicationService().availableChannels().equals(
                new java.util.LinkedHashSet<>(List.of("IN_APP", "EMAIL", "SMS", "SOCIAL"))), "Four default channels");

        System.out.println("PASS: communication adapter checks.");
    }
}
