package foodbridge.patterns.observer;

import java.util.Objects;

import foodbridge.models.operations.Event;
import foodbridge.models.operations.Notification;
import foodbridge.patterns.adapter.DeliveryReceipt;
import foodbridge.repositories.NotificationRepository;
import foodbridge.services.CommunicationService;

// Observer pattern - ConcreteObserver
/**
 * OBSERVER - ConcreteObserver. One per registered volunteer: saves a Notification the volunteer sees
 * in the Notifications screen. Built with a CommunicationService, it sends through that channel
 * (IN_APP, EMAIL, SMS) instead (Observer-Adapter bridge, H-03).
 */
public class VolunteerObserver implements EventObserver {
    private int volunteerId;
    private NotificationRepository repository;
    private CommunicationService communicationService;
    private String channel;

    public VolunteerObserver(int volunteerId) {
        this(volunteerId, new NotificationRepository());
    }

    public VolunteerObserver(int volunteerId, NotificationRepository repository) {
        this.volunteerId = volunteerId;
        this.repository = repository;
    }

    public VolunteerObserver(int volunteerId, CommunicationService communicationService, String channel) {
        if (communicationService == null) {
            throw new IllegalArgumentException("Communication service is required");
        }
        this.volunteerId = volunteerId;
        this.communicationService = communicationService;
        this.channel = channel;
    }

    @Override
    public void update(Event event, String message) {
        System.out.println("Volunteer " + volunteerId + ", event " + event.getId() + ": " + message);
        String subject = "Event \"" + event.getTitle() + "\"";
        if (communicationService == null) {
            repository.add(new Notification(volunteerId, subject + ": " + message));
            return;
        }
        try {
            DeliveryReceipt receipt = communicationService.notifyUser(volunteerId, subject, message, channel);
            if (!receipt.isSent()) {
                System.out.println("Volunteer " + volunteerId + " not reached: " + receipt.getDetail());
            }
        } catch (RuntimeException e) {
            // One unreachable volunteer must not stop the publisher notifying the others.
            System.out.println("Volunteer " + volunteerId + " not reached: " + e.getMessage());
        }
    }

    public int getVolunteerId() {
        return volunteerId;
    }

    /** Same volunteer = same observer, so a volunteer is never subscribed twice to one event. */
    @Override
    public boolean equals(Object other) {
        return other instanceof VolunteerObserver o && o.volunteerId == volunteerId;
    }

    @Override
    public int hashCode() {
        return Objects.hash(volunteerId);
    }
}
