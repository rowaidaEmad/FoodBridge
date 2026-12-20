package foodbridge.patterns.observer;

import foodbridge.models.operations.Event;
import foodbridge.repositories.NotificationRepository;

// Observer pattern - ConcreteObserver
/**
 * OBSERVER - ConcreteObserver. Audit of every event change, written to the console (as in FoodBridgeColdStart).
 * Volunteers get their own copy through VolunteerObserver; this logger watches every event, so it has no single
 * recipient and does not write notifications rows (recipient_user_id is NOT NULL). The repository is kept for
 * the constructor EventService uses and is available to subclasses that want a stored audit.
 */
public class NotificationLogger implements EventObserver {
    private final NotificationRepository repository;

    public NotificationLogger(NotificationRepository repository) {
        this.repository = repository;
    }

    @Override
    public void update(Event event, String message) {
        System.out.println("[NOTIFICATION] Event " + event.getId() + " (" + event.getTitle() + "): " + message);
    }

    protected NotificationRepository getRepository() {
        return repository;
    }
}
