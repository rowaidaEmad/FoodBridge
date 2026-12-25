package foodbridge.patterns.proxy;

import java.util.List;

import foodbridge.models.operations.Event;
import foodbridge.models.operations.EventRegistration;
import foodbridge.patterns.observer.EventObserver;

// Proxy pattern - Subject
// the interace which the realService and the proxy implement

public interface EventOperations {
    long create(Event value);

    Event findById(long id);

    List<Event> list();

    void announceChange(Event e, String msg);

    boolean update(Event event);

    void updateEvent(int id, Event data);

    boolean cancelEvent(long eventId);

    boolean reopenEvent(long eventId);

    void registerVolunteer(int eventId, int volunteerId);

    EventRegistration findRegistrationById(int registrationId);

    EventRegistration findRegistrationByTicketCode(String ticketCode);

    int countRegistrationsForEvent(int eventId);

    int sendEventReminder(int eventId, String channel);

    List<EventRegistration> listRegistrationsForEvent(int eventId);

    List<EventRegistration> listVolunteerRegistrations(int volunteerId);

    void markAttendance(int registrationId, String status, double hours);

    void revertAttendance(int registrationId, String previousStatus, double creditedHours);

    void subscribe(long eventId, EventObserver observer);

    void unsubscribe(long eventId, EventObserver observer);
}
