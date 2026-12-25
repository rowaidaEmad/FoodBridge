package foodbridge.services;

import java.util.List;

import foodbridge.models.operations.Event;
import foodbridge.models.operations.EventRegistration;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.observer.EventObserver;
import foodbridge.patterns.observer.EventPublisher;
import foodbridge.patterns.observer.NotificationLogger;
import foodbridge.patterns.observer.VolunteerObserver;
import foodbridge.patterns.proxy.EventOperations;
import foodbridge.repositories.EventRegistrationRepository;
import foodbridge.repositories.EventRepository;
import foodbridge.repositories.NotificationRepository;
import foodbridge.repositories.VolunteerRepository;

// Observer pattern - Client | Proxy pattern - RealSubject
/**
 * OBSERVER - Client, and PROXY - RealSubject (implements EventOperations).
 * Updates Events, creates EventRegistrations, publishes via EventPublisher.
 * Every registered volunteer is subscribed to their event, so an update or cancellation notifies them.
 */
public class EventService implements EventOperations {
    private final EventRepository repository;
    private final EventRegistrationRepository registrationRepository;
    private final VolunteerRepository volunteerRepository;
    private final NotificationRepository notificationRepository;
    private final EventPublisher publisher;

    public EventService() {
        repository = new EventRepository();
        registrationRepository = new EventRegistrationRepository();
        volunteerRepository = new VolunteerRepository();
        notificationRepository = new NotificationRepository();
        publisher = new EventPublisher();
        publisher.registerObserver(new NotificationLogger(notificationRepository));
        loadEventObservers();
    }

    /**
     * Subscribes every saved registration, since subscriptions only live in memory. Also called before each
     * notification so volunteers who registered from another window are included (duplicates are ignored).
     */
    private void loadEventObservers() {
        for (EventRegistration registration : registrationRepository.findAll()) {
            subscribe(registration.getEvent().getId(), observerFor(registration.getVolunteer().getId()));
        }
    }

    //protection proxy required :
    //currently completely unguarded (create, update, cancelEvent, announceChange, registerVolunteer, markAttendance).

    @Override
    public long create(Event value) {
        validate(value);
        repository.add(value);
        return value.getId();
    }

    @Override
    public Event findById(long id) {
        return requireEvent(Math.toIntExact(id));
    }

    @Override
    public List<Event> list() {
        return repository.findAll();
    }

    /** Sends a custom message to everyone following the event. */
    @Override
    public void announceChange(Event e, String msg) {
        if (msg == null || msg.isBlank()) {
            throw new IllegalArgumentException("Enter a message to announce.");
        }
        loadEventObservers();
        publisher.notifyObservers(e, msg.trim());
    }

    /** Saves the new details (scheduled events only) and notifies the registered volunteers. */
    @Override
    public boolean update(Event event) {
        validate(event);
        repository.update(event);
        loadEventObservers();
        publisher.updateEvent(event);
        return true;
    }

    @Override
    public void updateEvent(int id, Event data) {
        data.setId(id);
        update(data);
    }

    /** Returns false if the event is missing or already cancelled. */
    @Override
    public boolean cancelEvent(long eventId) {
        int id = Math.toIntExact(eventId);
        Event event = repository.findById(id);
        if (event == null || !repository.cancel(id)) {
            return false;
        }
        event.setStatus(Event.CANCELLED);
        loadEventObservers();
        publisher.notifyObservers(event, "This event has been cancelled");
        return true;
    }

    /** Reopens a cancelled event back to SCHEDULED and notifies registered volunteers. */
    @Override
    public boolean reopenEvent(long eventId) {
        int id = Math.toIntExact(eventId);
        Event event = repository.findById(id);
        if (event == null || !repository.reopen(id)) {
            return false;
        }
        event.setStatus(Event.SCHEDULED);
        loadEventObservers();
        publisher.notifyObservers(event, "This event has been reopened");
        return true;
    }

    @Override
    public void registerVolunteer(int eventId, int volunteerId) {
        Event event = requireEvent(eventId);
        if (event.isCancelled()) {
            throw new IllegalStateException("This event has been cancelled.");
        }
        Volunteer volunteer = volunteerRepository.findById(volunteerId);
        if (volunteer == null) {
            throw new IllegalArgumentException("No volunteer with id " + volunteerId);
        }
        String skill = event.getRequiredSkill();
        if (skill != null && !volunteer.hasSkill(skill)) {
            throw new IllegalArgumentException(event.getTitle() + " requires the skill " + skill + ".");
        }
        if (registrationRepository.exists(eventId, volunteerId)) {
            throw new IllegalStateException(volunteer.getName() + " is already registered for " + event.getTitle() + ".");
        }
        if (event.getCapacity() != null && registrationRepository.countByEvent(eventId) >= event.getCapacity()) {
            throw new IllegalStateException(
                    event.getTitle() + " is full (all " + event.getCapacity() + " tickets have been claimed).");
        }
        EventRegistration registration = new EventRegistration(event, volunteer);
        registration.setTicketCode(EventRegistration.generateTicketCode(eventId, volunteerId));
        registrationRepository.add(registration);
        subscribe(eventId, observerFor(volunteerId));
    }

    @Override
    public EventRegistration findRegistrationById(int registrationId) {
        EventRegistration registration = registrationRepository.findById(registrationId);
        if (registration == null) {
            throw new IllegalArgumentException("No registration with id " + registrationId);
        }
        return registration;
    }

    @Override
    public EventRegistration findRegistrationByTicketCode(String ticketCode) {
        if (ticketCode == null || ticketCode.isBlank()) {
            throw new IllegalArgumentException("Enter a ticket code.");
        }
        EventRegistration registration = registrationRepository.findByTicketCode(ticketCode.trim());
        if (registration == null) {
            throw new IllegalArgumentException("No event ticket found with code: " + ticketCode.trim());
        }
        return registration;
    }

    @Override
    public int countRegistrationsForEvent(int eventId) {
        return registrationRepository.countByEvent(eventId);
    }

    @Override
    public int sendEventReminder(int eventId, String channel) {
        Event event = requireEvent(eventId);
        if (event.isCancelled()) {
            throw new IllegalStateException("Cannot send reminders for a cancelled event.");
        }
        String targetChannel = (channel == null || channel.isBlank()) ? "IN_APP" : channel.trim();
        return new CommunicationService().sendEventReminder(eventId, targetChannel);
    }

    @Override
    public List<EventRegistration> listRegistrationsForEvent(int eventId) {
        return registrationRepository.findByEvent(eventId);
    }

    @Override
    public List<EventRegistration> listVolunteerRegistrations(int volunteerId) {
        return registrationRepository.findByVolunteer(volunteerId);
    }

    /** Attended hours are credited once; a registration already marked attended is left unchanged. */
    @Override
    public void markAttendance(int registrationId, String status, double hours) {
        EventRegistration registration = registrationRepository.findById(registrationId);
        if (registration == null) {
            throw new IllegalArgumentException("No registration with id " + registrationId);
        }
        if (EventRegistration.ATTENDED.equals(registration.getAttendanceStatus())) {
            return;
        }
        registration.updateAttendance(status);
        if (!EventRegistration.ATTENDED.equals(status)) {
            registrationRepository.update(registration);
            return;
        }
        if (hours <= 0) {
            throw new IllegalArgumentException("Hours must be more than 0.");
        }
        registrationRepository.saveAttended(registration, hours);
    }

    /** Restores a registration's attendance status and rolls back any credited event hours. */
    @Override
    public void revertAttendance(int registrationId, String previousStatus, double creditedHours) {
        EventRegistration registration = findRegistrationById(registrationId);
        String targetStatus = (previousStatus == null || previousStatus.isBlank())
                ? EventRegistration.REGISTERED
                : previousStatus;
        registration.updateAttendance(targetStatus);
        registrationRepository.revertAttendance(registration, creditedHours);
    }

    @Override
    public void subscribe(long eventId, EventObserver observer) {
        publisher.subscribe(Math.toIntExact(eventId), observer);
    }

    @Override
    public void unsubscribe(long eventId, EventObserver observer) {
        publisher.unsubscribe(Math.toIntExact(eventId), observer);
    }

    public EventPublisher publisher() {
        return publisher;
    }

    private VolunteerObserver observerFor(int volunteerId) {
        return new VolunteerObserver(volunteerId, notificationRepository);
    }

    private static void validate(Event event) {
        if (event == null || event.getTitle() == null || event.getDate() == null || event.getType() == null) {
            throw new IllegalArgumentException("Title, date and type are required.");
        }
    }

    private Event requireEvent(int id) {
        Event event = repository.findById(id);
        if (event == null) {
            throw new IllegalArgumentException("No event with id " + id);
        }
        return event;
    }
}
