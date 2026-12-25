package foodbridge.services;

import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import foodbridge.models.operations.Event;
import foodbridge.models.operations.EventRegistration;
import foodbridge.models.operations.Notification;
import foodbridge.models.users.Beneficiary;
import foodbridge.models.users.Donor;
import foodbridge.models.users.User;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.adapter.DeliveryReceipt;
import foodbridge.patterns.adapter.EmailNotificationAdapter;
import foodbridge.patterns.adapter.InAppNotificationAdapter;
import foodbridge.patterns.adapter.NotificationChannel;
import foodbridge.patterns.adapter.NotificationMessage;
import foodbridge.patterns.adapter.SmsNotificationAdapter;
import foodbridge.patterns.adapter.SocialMediaAdapter;
import foodbridge.repositories.EventRegistrationRepository;
import foodbridge.repositories.NotificationRepository;
import foodbridge.repositories.UserRepository;

// Adapter pattern - Client
/**
 * ADAPTER - Client. Sends messages through NotificationChannel only: it never sees the vendor classes
 * behind the adapters. Every delivery that is not IN_APP is also saved as a notifications row (the delivery log).
 * Public API frozen for teammates (H-02 contract): notifyUser, broadcastByRole, sendEventReminder,
 * publishSocialOutreach, register, availableChannels.
 */
public class CommunicationService {
    public static final String DONOR = "DONOR";
    public static final String VOLUNTEER = "VOLUNTEER";
    public static final String BENEFICIARY = "BENEFICIARY";

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final Map<String, NotificationChannel> channels = new LinkedHashMap<>();
    private final UserRepository userRepository;
    private final EventRegistrationRepository registrationRepository;
    private final NotificationRepository notificationRepository;

    /** Registers the four standard channels: IN_APP, EMAIL, SMS, SOCIAL. */
    public CommunicationService() {
        this(new UserRepository(), new EventRegistrationRepository(), new NotificationRepository());
        register(new InAppNotificationAdapter(notificationRepository));
        register(new EmailNotificationAdapter());
        register(new SmsNotificationAdapter());
        register(new SocialMediaAdapter());
    }

    /** Registers no channel: call register(...) for each one (used by tests with fake channels). */
    public CommunicationService(UserRepository userRepository, EventRegistrationRepository registrationRepository,
            NotificationRepository notificationRepository) {
        this.userRepository = userRepository;
        this.registrationRepository = registrationRepository;
        this.notificationRepository = notificationRepository;
    }

    /** Adds a channel, replacing any channel with the same name. */
    public void register(NotificationChannel channel) {
        if (channel == null || channel.channelName() == null || channel.channelName().isBlank()) {
            throw new IllegalArgumentException("Channel with a name is required");
        }
        channels.put(normalize(channel.channelName()), channel);
    }

    public Set<String> availableChannels() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(channels.keySet()));
    }

    /** Sends to one user. A missing or invalid email/phone gives a FAILED receipt, not an exception. */
    public DeliveryReceipt notifyUser(int userId, String subject, String body, String channel) {
        NotificationChannel target = channelFor(channel);
        requireBody(body);
        User user = userRepository.findById(userId);
        if (user == null) {
            throw new IllegalArgumentException("No user with id " + userId);
        }
        return deliver(target, user, subject, body);
    }

    /**
     * Sends to every active user with the role (DONOR, VOLUNTEER or BENEFICIARY). A failure for one
     * recipient never stops the others. Returns how many were SENT.
     */
    public int broadcastByRole(String role, String subject, String body, String channel) {
        Class<? extends User> type = roleType(role);
        NotificationChannel target = channelFor(channel);
        requireBody(body);
        int sent = 0;
        for (User user : userRepository.findAll()) {
            if (!user.isActive() || !type.isInstance(user)) {
                continue;
            }
            sent += safeDeliver(target, user, subject, body);
        }
        return sent;
    }

    /** Standard reminder to every volunteer registered for the event. Returns how many were SENT. */
    public int sendEventReminder(int eventId, String channel) {
        return notifyEventVolunteers(eventId, null, null, channel);
    }

    /**
     * Custom message to every volunteer registered for the event; with a blank subject and body the standard
     * reminder text is used. Returns how many were SENT.
     */
    public int notifyEventVolunteers(int eventId, String subject, String body, String channel) {
        NotificationChannel target = channelFor(channel);
        List<EventRegistration> registrations = registrationRepository.findByEvent(eventId);
        if (registrations.isEmpty()) {
            return 0;
        }
        Event event = registrations.get(0).getEvent();
        if (event.isCancelled()) {
            throw new IllegalStateException("\"" + event.getTitle() + "\" has been cancelled.");
        }
        boolean standard = (subject == null || subject.isBlank()) && (body == null || body.isBlank());
        String finalSubject = standard ? "Reminder: " + event.getTitle() : subject;
        if (!standard) {
            requireBody(body);
        }
        int sent = 0;
        for (EventRegistration registration : registrations) {
            int volunteerId = registration.getVolunteer().getId();
            String messageBody = standard ? reminderText(event, registration.getTicketCode()) : body;
            try {
                User volunteer = userRepository.findById(volunteerId);
                if (volunteer == null || !volunteer.isActive()) {
                    continue;
                }
                sent += safeDeliver(target, volunteer, finalSubject, messageBody);
            } catch (RuntimeException e) {
                System.out.println("[COMMUNICATION] Could not reach volunteer " + volunteerId + ": " + e.getMessage());
            }
        }
        return sent;
    }

    /** Public post on the SOCIAL channel; logged under the admin's id (recipient_user_id cannot be null). */
    public DeliveryReceipt publishSocialOutreach(int adminId, String subject, String body) {
        NotificationChannel target = channelFor(NotificationChannel.SOCIAL);
        requireBody(body);
        DeliveryReceipt receipt = target.send(new NotificationMessage(0, "Public", null, null, subject, body));
        log(adminId, receipt, subject, body);
        return receipt;
    }

    /** Newest EMAIL / SMS / SOCIAL deliveries. */
    public List<Notification> deliveryLog() {
        return notificationRepository.findDeliveryLog();
    }

    private int safeDeliver(NotificationChannel target, User user, String subject, String body) {
        try {
            return deliver(target, user, subject, body).isSent() ? 1 : 0;
        } catch (RuntimeException e) {
            System.out.println("[COMMUNICATION] Could not reach user " + user.getId() + ": " + e.getMessage());
            return 0;
        }
    }

    private DeliveryReceipt deliver(NotificationChannel target, User user, String subject, String body) {
        NotificationMessage message = new NotificationMessage(user.getId(), user.getName(), user.getEmail(),
                user.getPhone(), subject, body);
        DeliveryReceipt receipt = target.send(message);
        log(user.getId(), receipt, subject, body);
        return receipt;
    }

    /** IN_APP already saved its own row (the inbox entry); every other channel is logged here. */
    private void log(int recipientId, DeliveryReceipt receipt, String subject, String body) {
        System.out.println("[COMMUNICATION] " + receipt);
        if (NotificationChannel.IN_APP.equals(receipt.getChannel())) {
            return;
        }
        Notification entry = new Notification(recipientId, body.trim());
        entry.setChannel(receipt.getChannel());
        entry.setSubject(subject == null || subject.isBlank() ? null : subject.trim());
        entry.setDeliveryStatus(receipt.getStatus());
        entry.setExternalReference(receipt.isSent() ? receipt.getExternalReference() : truncate(receipt.getDetail()));
        notificationRepository.add(entry);
    }

    private NotificationChannel channelFor(String channel) {
        NotificationChannel target = channel == null ? null : channels.get(normalize(channel));
        if (target == null) {
            throw new IllegalArgumentException("Unknown channel " + channel + ". Available: " + channels.keySet());
        }
        return target;
    }

    private static Class<? extends User> roleType(String role) {
        String value = role == null ? "" : normalize(role);
        return switch (value) {
            case DONOR -> Donor.class;
            case VOLUNTEER -> Volunteer.class;
            case BENEFICIARY -> Beneficiary.class;
            default -> throw new IllegalArgumentException("Role must be DONOR, VOLUNTEER or BENEFICIARY.");
        };
    }

    private static void requireBody(String body) {
        if (body == null || body.isBlank()) {
            throw new IllegalArgumentException("Enter a message to send.");
        }
    }

    private static String reminderText(Event event, String ticketCode) {
        StringBuilder text = new StringBuilder("You are registered for \"").append(event.getTitle()).append("\"");
        if (event.getDate() != null) {
            text.append(" on ").append(event.getDate().format(WHEN));
        }
        if (event.getLocation() != null && !event.getLocation().isBlank()) {
            text.append(" at ").append(event.getLocation());
        }
        if (ticketCode != null && !ticketCode.isBlank()) {
            text.append(" (Ticket: ").append(ticketCode).append(")");
        }
        return text.append(". See you there!").toString();
    }

    /** external_reference is VARCHAR(150); a FAILED delivery stores its reason there. */
    private static String truncate(String text) {
        return text == null || text.length() <= 150 ? text : text.substring(0, 150);
    }

    private static String normalize(String name) {
        return name.trim().toUpperCase(Locale.ROOT);
    }
}
