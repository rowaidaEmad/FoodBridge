package foodbridge.patterns.proxy;

import java.util.List;
import java.util.Objects;

import foodbridge.controllers.AuthController;
import foodbridge.models.enums.AdminPermission;
import foodbridge.models.operations.Event;
import foodbridge.models.operations.EventRegistration;
import foodbridge.patterns.observer.EventObserver;
import foodbridge.services.EventService;

// Proxy pattern - Protection Proxy

/*
 event proxy : protection proxy for EventOperations.
 enforces session authentication, role rules, and fine-grained AdminPermission checks before delegating to the real EventService.
 */


public class EventServiceProxy implements EventOperations {

    private final EventService realService;
    private final AccessGuard guard;

    public EventServiceProxy(EventService realService, AuthController auth, AdminOperations adminService) {
        this.realService = Objects.requireNonNull(realService, "Real EventService is required.");
        this.guard = new AccessGuard(auth, adminService);
    }

    // user gotta has MANAGE_EVENTS permission in order to :
    // creat, update, announceChange, cancelEvent,

    //MANAGE_EVENTS and MANAGE_VOLUNTEERS for :
    // registerVolunteer, listRegistrationsForEvent, markAttendance

    @Override
    public long create(Event value) {
        guard.requireAdminPermission(AdminPermission.MANAGE_EVENTS);
        return realService.create(value);
    }

    @Override
    public Event findById(long id) {
        guard.requireActiveUser();
        return realService.findById(id);
    }

    @Override
    public List<Event> list() {
        guard.requireActiveUser();
        return realService.list();
    }

    @Override
    public void announceChange(Event e, String msg) {
        guard.requireAdminPermission(AdminPermission.MANAGE_EVENTS);
        realService.announceChange(e, msg);
    }

    @Override
    public boolean update(Event event) {
        guard.requireAdminPermission(AdminPermission.MANAGE_EVENTS);
        return realService.update(event);
    }

    @Override
    public void updateEvent(int id, Event data) {
        guard.requireAdminPermission(AdminPermission.MANAGE_EVENTS);
        realService.updateEvent(id, data);
    }

    @Override
    public boolean cancelEvent(long eventId) {
        guard.requireAdminPermission(AdminPermission.MANAGE_EVENTS);
        return realService.cancelEvent(eventId);
    }

    @Override
    public boolean reopenEvent(long eventId) {
        guard.requireAdminPermission(AdminPermission.MANAGE_EVENTS);
        return realService.reopenEvent(eventId);
    }

    @Override
    public void registerVolunteer(int eventId, int volunteerId) {
        guard.requireSelfVolunteerOrAdmin(volunteerId, AdminPermission.MANAGE_EVENTS, AdminPermission.MANAGE_VOLUNTEERS);
        realService.registerVolunteer(eventId, volunteerId);
    }

    @Override
    public EventRegistration findRegistrationById(int registrationId) {
        guard.requireAdminPermission(AdminPermission.MANAGE_EVENTS, AdminPermission.MANAGE_VOLUNTEERS);
        return realService.findRegistrationById(registrationId);
    }

    @Override
    public EventRegistration findRegistrationByTicketCode(String ticketCode) {
        guard.requireAdminPermission(AdminPermission.MANAGE_EVENTS, AdminPermission.MANAGE_VOLUNTEERS);
        return realService.findRegistrationByTicketCode(ticketCode);
    }

    @Override
    public int countRegistrationsForEvent(int eventId) {
        guard.requireActiveUser();
        return realService.countRegistrationsForEvent(eventId);
    }

    @Override
    public int sendEventReminder(int eventId, String channel) {
        guard.requireAdminPermission(AdminPermission.MANAGE_EVENTS);
        return realService.sendEventReminder(eventId, channel);
    }

    @Override
    public List<EventRegistration> listRegistrationsForEvent(int eventId) {
        guard.requireAdminPermission(AdminPermission.MANAGE_EVENTS, AdminPermission.MANAGE_VOLUNTEERS);
        return realService.listRegistrationsForEvent(eventId);
    }

    @Override
    public List<EventRegistration> listVolunteerRegistrations(int volunteerId) {
        guard.requireSelfVolunteerOrAdmin(volunteerId);
        return realService.listVolunteerRegistrations(volunteerId);
    }

    @Override
    public void markAttendance(int registrationId, String status, double hours) {
        guard.requireAdminPermission(AdminPermission.MANAGE_EVENTS, AdminPermission.MANAGE_VOLUNTEERS);
        realService.markAttendance(registrationId, status, hours);
    }

    @Override
    public void revertAttendance(int registrationId, String previousStatus, double creditedHours) {
        guard.requireAdminPermission(AdminPermission.MANAGE_EVENTS, AdminPermission.MANAGE_VOLUNTEERS);
        realService.revertAttendance(registrationId, previousStatus, creditedHours);
    }

    @Override
    public void subscribe(long eventId, EventObserver observer) {
        guard.requireActiveUser();
        realService.subscribe(eventId, observer);
    }

    @Override
    public void unsubscribe(long eventId, EventObserver observer) {
        guard.requireActiveUser();
        realService.unsubscribe(eventId, observer);
    }
}
