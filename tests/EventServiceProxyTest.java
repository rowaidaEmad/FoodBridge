import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.List;

import foodbridge.controllers.AuthController;
import foodbridge.controllers.EventController;
import foodbridge.models.enums.AdminPermission;
import foodbridge.models.lookups.Area;
import foodbridge.models.lookups.EventType;
import foodbridge.models.operations.Event;
import foodbridge.models.operations.EventRegistration;
import foodbridge.models.users.Admin;
import foodbridge.models.users.Donor;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.singleton.DatabaseManager;
import foodbridge.repositories.AreaRepository;
import foodbridge.repositories.EventTypeRepository;
import foodbridge.repositories.UserRepository;
import foodbridge.services.AdminService;

/**
 * Integration tests for EventServiceProxy (Protection Proxy).
 * Always run via tests/run-proxy-tests.py against a disposable PostgreSQL cluster.
 */
public class EventServiceProxyTest {
    private static int assertions;

    private static void check(boolean ok, String message) {
        assertions++;
        if (!ok) {
            throw new AssertionError(message);
        }
    }

    private static void denies(Runnable action, String message) {
        assertions++;
        try {
            action.run();
        } catch (SecurityException expected) {
            return;
        }
        throw new AssertionError("Expected SecurityException: " + message);
    }

    public static void main(String[] args) throws Exception {
        try (Connection c = DatabaseManager.getInstance().getConnection()) {
            if (!"foodbridge_proxy_test".equals(c.getCatalog())) {
                throw new IllegalStateException("Refusing to modify a non-test database: " + c.getCatalog());
            }
        }

        AuthController auth = new AuthController();
        UserRepository users = new UserRepository();
        AdminService adminService = new AdminService();
        EventType eventType = new EventTypeRepository().findAll().get(0);
        Area area = new AreaRepository().findAll().get(0);

        // Register real accounts via AuthController so PBKDF2 login works cleanly
        Donor donor = new Donor();
        donor.setName("Proxy Donor");
        donor.changeEmail("pdonor@test.local");
        donor.setArea(area);
        auth.register(donor, "secret123");

        Volunteer vol1 = new Volunteer();
        vol1.setName("Proxy Volunteer 1");
        vol1.changeEmail("pvol1@test.local");
        vol1.setArea(area);
        auth.register(vol1, "secret123");

        Volunteer vol2 = new Volunteer();
        vol2.setName("Proxy Volunteer 2");
        vol2.changeEmail("pvol2@test.local");
        vol2.setArea(area);
        auth.register(vol2, "secret123");

        Admin admin = new Admin();
        admin.setName("Proxy Admin");
        admin.changeEmail("padmin@test.local");
        admin.setArea(area);
        admin.setPasswordHash(users.findByEmail("pdonor@test.local").getPasswordHash());
        users.add(admin);

        // Proxy-backed EventController
        EventController protectedEvents = new EventController(auth);

        // 1. Logged-out caller is denied everything
        denies(protectedEvents::listEvents, "Logged-out user cannot list events");
        denies(() -> protectedEvents.createEvent(sampleEvent("Unauth", eventType)), "Logged-out user cannot create event");
        denies(() -> protectedEvents.registerVolunteer(1, vol1.getId()), "Logged-out user cannot register");

        // 2. Donor can read events, but cannot create/update/cancel/register volunteers
        auth.login("pdonor@test.local", "secret123");
        check(protectedEvents.listEvents().isEmpty(), "Logged-in donor can list events");
        denies(() -> protectedEvents.createEvent(sampleEvent("Donor Event", eventType)), "Donor cannot create event");
        denies(() -> protectedEvents.cancelEvent(1), "Donor cannot cancel event");
        denies(() -> protectedEvents.registerVolunteer(1, vol1.getId()), "Donor cannot register a volunteer");
        auth.logout();

        // 3. Admin WITHOUT MANAGE_EVENTS permission is denied admin event operations
        auth.login("padmin@test.local", "secret123");
        check(protectedEvents.listEvents().isEmpty(), "Admin without MANAGE_EVENTS can still read events list");
        denies(() -> protectedEvents.createEvent(sampleEvent("No Perm Event", eventType)),
                "Admin without MANAGE_EVENTS cannot create event");
        denies(() -> protectedEvents.cancelEvent(1),
                "Admin without MANAGE_EVENTS cannot cancel event");
        denies(() -> protectedEvents.listRegistrationsForEvent(1),
                "Admin without MANAGE_EVENTS cannot inspect event registrations");

        // 4. Grant MANAGE_EVENTS -> Admin can create, update, announce, mark attendance, cancel
        check(adminService.addPermission(admin.getId(), AdminPermission.MANAGE_EVENTS.key()),
                "MANAGE_EVENTS permission granted");
        int eventId = Math.toIntExact(protectedEvents.createEvent(sampleEvent("Spring Drive", eventType)));
        check(eventId > 0, "Admin with MANAGE_EVENTS can create event");
        check(protectedEvents.getEvent(eventId) != null, "Created event can be fetched");

        Event updated = sampleEvent("Spring Drive Updated", eventType);
        protectedEvents.updateEvent(eventId, updated);
        check("Spring Drive Updated".equals(protectedEvents.getEvent(eventId).getTitle()),
                "Admin with MANAGE_EVENTS can update event");

        // 5. Volunteer rules: self registration allowed (issues ticket), registering another volunteer or admin ops denied
        auth.logout();
        auth.login("pvol1@test.local", "secret123");
        check(protectedEvents.listEvents().size() == 1, "Volunteer can list events");
        protectedEvents.registerVolunteer(eventId, vol1.getId());
        List<EventRegistration> vol1Regs = protectedEvents.listVolunteerRegistrations(vol1.getId());
        check(vol1Regs.size() == 1, "Volunteer can view own registrations");
        String ticketCode = vol1Regs.get(0).getTicketCode();
        check(ticketCode != null && ticketCode.startsWith("TKT-E" + eventId + "-V" + vol1.getId() + "-"),
                "Registration should auto-generate a unique ticket code");
        check(vol1Regs.get(0).formatTicket().contains(ticketCode),
                "Formatted event ticket pass should include the ticket code");
        check(protectedEvents.countRegistrationsForEvent(eventId) == 1,
                "Volunteer can check seat count for an event");
        denies(() -> protectedEvents.getRegistrationByTicket(ticketCode),
                "Volunteer cannot look up registrations by ticket code via admin lookup");
        denies(() -> protectedEvents.sendEventReminder(eventId, "IN_APP"),
                "Volunteer cannot send event reminders");
        denies(() -> protectedEvents.registerVolunteer(eventId, vol2.getId()),
                "Volunteer cannot register another volunteer");
        denies(() -> protectedEvents.listVolunteerRegistrations(vol2.getId()),
                "Volunteer cannot view another volunteer's registrations");
        denies(() -> protectedEvents.listRegistrationsForEvent(eventId),
                "Volunteer cannot list all registrations for an event");
        denies(() -> protectedEvents.createEvent(sampleEvent("Vol Event", eventType)),
                "Volunteer cannot create events");
        denies(() -> protectedEvents.announceChange(eventId, "Hi"),
                "Volunteer cannot announce changes");
        denies(() -> protectedEvents.cancelEvent(eventId),
                "Volunteer cannot cancel events");

        // 6. Admin with MANAGE_EVENTS can view registrations, look up by ticket, enforce capacity, send reminder, mark attendance, announce, cancel
        auth.logout();
        auth.login("padmin@test.local", "secret123");
        List<EventRegistration> regs = protectedEvents.listRegistrationsForEvent(eventId);
        check(regs.size() == 1, "Admin with MANAGE_EVENTS sees event registrations");
        EventRegistration foundByTicket = protectedEvents.getRegistrationByTicket(ticketCode.toLowerCase());
        check(foundByTicket.getId() == regs.get(0).getId(),
                "Admin with MANAGE_EVENTS can look up registration by ticket code (case-insensitive)");

        // Capacity enforcement: cap event at 1 seat -> registering vol2 must fail
        Event capped = protectedEvents.getEvent(eventId);
        capped.setCapacity(1);
        protectedEvents.updateEvent(eventId, capped);
        check(Integer.valueOf(1).equals(protectedEvents.getEvent(eventId).getCapacity()),
                "Updated event capacity should persist");
        try {
            protectedEvents.registerVolunteer(eventId, vol2.getId());
            throw new AssertionError("Registering beyond event capacity should have failed");
        } catch (IllegalStateException expected) {
            assertions++;
        }

        check(protectedEvents.sendEventReminder(eventId, "IN_APP") == 1,
                "Admin with MANAGE_EVENTS can send event reminder to registered volunteers");
        protectedEvents.markAttendance(foundByTicket.getId(), EventRegistration.ATTENDED, 3.0);
        protectedEvents.announceChange(eventId, "Bring water");

        // 7. Revoke MANAGE_EVENTS live -> immediately blocked again!
        check(adminService.removePermission(admin.getId(), AdminPermission.MANAGE_EVENTS.key()),
                "MANAGE_EVENTS permission revoked");
        denies(() -> protectedEvents.cancelEvent(eventId),
                "Admin is immediately blocked after MANAGE_EVENTS is revoked");
        denies(() -> protectedEvents.announceChange(eventId, "Blocked"),
                "Admin cannot announce after MANAGE_EVENTS is revoked");

        // Re-grant and verify cancel succeeds
        adminService.addPermission(admin.getId(), AdminPermission.MANAGE_EVENTS.key());
        check(protectedEvents.cancelEvent(eventId), "Admin can cancel event after permission restored");

        System.out.println("PASS: " + assertions + " EventServiceProxy protection assertions.");
        System.exit(0);
    }

    private static Event sampleEvent(String title, EventType type) {
        Event event = new Event();
        event.setTitle(title);
        event.setDescription("Proxy test event");
        event.setDate(LocalDateTime.now().plusDays(3));
        event.setLocation("Cairo");
        event.setType(type);
        return event;
    }
}
