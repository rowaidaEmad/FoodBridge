package foodbridge.controllers;

import java.util.List;

import foodbridge.models.lookups.EventType;
import foodbridge.models.operations.Event;
import foodbridge.models.operations.EventRegistration;
import foodbridge.patterns.observer.EventObserver;
import foodbridge.patterns.proxy.EventOperations;
import foodbridge.patterns.proxy.EventServiceProxy;
import foodbridge.patterns.proxy.remote.AdminOperationsFactory;
import foodbridge.repositories.EventTypeRepository;
import foodbridge.services.EventService;

 // Events and volunteer registration (always protected by EventServiceProxy).

public class EventController {
    private final EventOperations eventService;
    private final EventTypeRepository eventTypeRepository;

    public EventController(AuthController authController) {
        this.eventService = new EventServiceProxy(new EventService(), authController, AdminOperationsFactory.create());
        this.eventTypeRepository = new EventTypeRepository();
    }

    public long createEvent(Event event) {
        return eventService.create(event);
    }

    public void updateEvent(int id, Event data) {
        eventService.updateEvent(id, data);
    }

    public void registerVolunteer(int eventId, int volunteerId) {
        eventService.registerVolunteer(eventId, volunteerId);
    }

    public boolean cancelEvent(long eventId) {
        return eventService.cancelEvent(eventId);
    }

    public boolean reopenEvent(long eventId) {
        return eventService.reopenEvent(eventId);
    }

    public List<Event> listEvents() {
        return eventService.list();
    }

    public Event getEvent(long id) {
        return eventService.findById(id);
    }

    public void announceChange(Event event, String message) {
        eventService.announceChange(event, message);
    }

    public void announceChange(int eventId, String message) {
        eventService.announceChange(eventService.findById(eventId), message);
    }

    public EventRegistration getRegistration(int registrationId) {
        return eventService.findRegistrationById(registrationId);
    }

    public EventRegistration getRegistrationByTicket(String ticketCode) {
        return eventService.findRegistrationByTicketCode(ticketCode);
    }

    public int countRegistrationsForEvent(int eventId) {
        return eventService.countRegistrationsForEvent(eventId);
    }

    public int sendEventReminder(int eventId, String channel) {
        return eventService.sendEventReminder(eventId, channel);
    }

    public List<EventRegistration> listRegistrationsForEvent(int eventId) {
        return eventService.listRegistrationsForEvent(eventId);
    }

    public List<EventRegistration> listVolunteerRegistrations(int volunteerId) {
        return eventService.listVolunteerRegistrations(volunteerId);
    }

    public void markAttendance(int registrationId, String status, double hours) {
        eventService.markAttendance(registrationId, status, hours);
    }

    public void revertAttendance(int registrationId, String previousStatus, double creditedHours) {
        eventService.revertAttendance(registrationId, previousStatus, creditedHours);
    }

    public List<EventType> listEventTypes() {
        return eventTypeRepository.findAll();
    }

    public void subscribe(long eventId, EventObserver observer) {
        eventService.subscribe(eventId, observer);
    }

    public void unsubscribe(long eventId, EventObserver observer) {
        eventService.unsubscribe(eventId, observer);
    }
}
