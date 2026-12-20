package foodbridge.patterns.proxy;

import java.util.*;
import java.util.stream.Collectors;

import foodbridge.controllers.AuthController;
import foodbridge.models.enums.AdminPermission;
import foodbridge.models.operations.Event;
import foodbridge.models.operations.EventRegistration;
import foodbridge.models.users.Admin;
import foodbridge.models.users.User;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.observer.EventObserver;
import foodbridge.services.EventService;

// Proxy pattern - Protection Proxy

/*
 event proxy : protection proxy for EventOperations.
 enforces session authentication, role rules, and fine-grained AdminPermission checks before delegating to the real EventService.
 */


public class EventServiceProxy implements EventOperations {

    private final EventService realService;
    private final AuthController auth;
    private final AdminOperations adminService;


    public EventServiceProxy(EventService realService, AuthController auth, AdminOperations adminService) {
        this.realService = Objects.requireNonNull(realService, "Real EventService is required.");
        this.auth = Objects.requireNonNull(auth, "AuthController is required.");
        this.adminService = Objects.requireNonNull(adminService, "AdminOperations is required.");
    }

    // user gotta has MANAGE_EVENTS permission in order to :
    // creat, update, announceChange, cancelEvent,

    //MANAGE_EVENTS and MANAGE_VOLUNTEERS for :
    // registerVolunteer, listRegistrationsForEvent, markAttendance

    @Override
    public long create(Event value) {
        requireAdminPermission(AdminPermission.MANAGE_EVENTS);
        return realService.create(value);
    }

    @Override
    public Event findById(long id) {
        requireActiveUser();
        return realService.findById(id);
    }

    @Override
    public List<Event> list() {
        requireActiveUser();
        return realService.list();
    }

    @Override
    public void announceChange(Event e, String msg) {
        requireAdminPermission(AdminPermission.MANAGE_EVENTS);
        realService.announceChange(e, msg);
    }

    @Override
    public boolean update(Event event) {
        requireAdminPermission(AdminPermission.MANAGE_EVENTS);
        return realService.update(event);
    }

    @Override
    public void updateEvent(int id, Event data) {
        requireAdminPermission(AdminPermission.MANAGE_EVENTS);
        realService.updateEvent(id, data);
    }

    @Override
    public boolean cancelEvent(long eventId) {
        requireAdminPermission(AdminPermission.MANAGE_EVENTS);
        return realService.cancelEvent(eventId);
    }

    @Override
    public void registerVolunteer(int eventId, int volunteerId) {
        requireSelfOrAdmin(volunteerId, AdminPermission.MANAGE_EVENTS, AdminPermission.MANAGE_VOLUNTEERS);
        realService.registerVolunteer(eventId, volunteerId);
    }

    @Override
    public List<EventRegistration> listRegistrationsForEvent(int eventId) {
        requireAdminPermission(AdminPermission.MANAGE_EVENTS, AdminPermission.MANAGE_VOLUNTEERS);
        return realService.listRegistrationsForEvent(eventId);
    }

    @Override
    public List<EventRegistration> listVolunteerRegistrations(int volunteerId) {
        requireSelfOrAdmin(volunteerId);
        return realService.listVolunteerRegistrations(volunteerId);
    }

    @Override
    public void markAttendance(int registrationId, String status, double hours) {
        requireAdminPermission(AdminPermission.MANAGE_EVENTS, AdminPermission.MANAGE_VOLUNTEERS);
        realService.markAttendance(registrationId, status, hours);
    }

    @Override
    public void subscribe(long eventId, EventObserver observer) {
        requireActiveUser();
        realService.subscribe(eventId, observer);
    }

    @Override
    public void unsubscribe(long eventId, EventObserver observer) {
        requireActiveUser();
        realService.unsubscribe(eventId, observer);
    }

    private User requireActiveUser() {
        User current = auth.getCurrentUser();
        if (current == null || !current.isActive()) {
            throw new SecurityException("Please log in with an active account to access events.");
        }
        return current;
    }


    private Admin requireAdminPermission(AdminPermission... required) {
        User current = requireActiveUser();

        if (!(current instanceof Admin admin)) {
            throw new SecurityException("Access denied: admin privileges are required.");
        }

        if (!adminService.isAdmin(admin.getId())) {
            throw new SecurityException("Access denied: admin privileges are required.");
        }

        if (required.length == 0) {
            return admin;
        }

        Set<String> keys = new HashSet<>();

        for (AdminPermission permission : required) {
            keys.add(permission.key());
        }

        if (!adminService.hasAnyPermission(admin.getId(), keys)) {
            throw new SecurityException("Access denied: missing required permission ("+ String.join(" or ", keys) + ").");
        }

        return admin;
    }

    private void requireSelfOrAdmin(int volunteerId, AdminPermission... adminPermissions) {
        User current = requireActiveUser();
        if (current instanceof Volunteer && current.getId() == volunteerId) {
            return;
        }
        if (current instanceof Admin) {
            requireAdminPermission(adminPermissions);
            return;
        }
        throw new SecurityException("Access denied: you can only manage your own event registrations.");
    }
}
