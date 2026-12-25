import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import foodbridge.controllers.AdminController;
import foodbridge.controllers.AuthController;
import foodbridge.controllers.DonationController;
import foodbridge.controllers.EventController;
import foodbridge.controllers.PickupController;
import foodbridge.controllers.UserController;
import foodbridge.models.donations.DonationDetails;
import foodbridge.models.donations.FoodItem;
import foodbridge.models.enums.AdminPermission;
import foodbridge.models.lookups.Area;
import foodbridge.models.lookups.EventType;
import foodbridge.models.lookups.FoodCategory;
import foodbridge.models.lookups.Unit;
import foodbridge.models.operations.AuditLogEntry;
import foodbridge.models.operations.Event;
import foodbridge.models.operations.EventRegistration;
import foodbridge.models.operations.PickupTask;
import foodbridge.models.users.Admin;
import foodbridge.models.users.Donor;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.command.AnnounceEventCommand;
import foodbridge.patterns.command.AssignVolunteerCommand;
import foodbridge.patterns.command.CancelEventCommand;
import foodbridge.patterns.command.Command;
import foodbridge.patterns.command.CommandInvoker;
import foodbridge.patterns.command.GrantPermissionCommand;
import foodbridge.patterns.command.MacroCommand;
import foodbridge.patterns.command.MarkAttendanceCommand;
import foodbridge.patterns.command.RevokePermissionCommand;
import foodbridge.patterns.command.SendEventReminderCommand;
import foodbridge.patterns.command.ToggleUserActiveCommand;
import foodbridge.patterns.command.UnassignVolunteerCommand;
import foodbridge.patterns.command.UpdateEventCommand;
import foodbridge.patterns.singleton.DatabaseManager;
import foodbridge.repositories.AreaRepository;
import foodbridge.repositories.AuditLogRepository;
import foodbridge.repositories.EventTypeRepository;
import foodbridge.repositories.FoodCategoryRepository;
import foodbridge.repositories.NotificationRepository;
import foodbridge.repositories.UnitRepository;
import foodbridge.repositories.UserRepository;
import foodbridge.repositories.VolunteerRepository;
import foodbridge.services.AdminService;

/**
 * Integration tests for the Command Pattern (CommandInvoker, Undo stack,
 * AuditLogRepository, all concrete commands, and Protection Proxy collaboration).
 * Run via: python3 tests/run-proxy-tests.py --test-class CommandPatternTest --module command
 */
public class CommandPatternTest {
    private static int assertions;

    private static void check(boolean ok, String message) {
        assertions++;
        if (!ok) {
            throw new AssertionError(message);
        }
    }

    private static void expects(Class<? extends Throwable> type, Runnable action, String message) {
        assertions++;
        try {
            action.run();
        } catch (Throwable ex) {
            if (type.isInstance(ex)) {
                return;
            }
            throw new AssertionError(message + " (got " + ex.getClass().getSimpleName() + ": " + ex.getMessage() + ")", ex);
        }
        throw new AssertionError("Expected " + type.getSimpleName() + ": " + message);
    }

    public static void main(String[] args) throws Exception {
        try (Connection c = DatabaseManager.getInstance().getConnection()) {
            if (!c.getCatalog().endsWith("_test")) {
                throw new IllegalStateException("Refusing to modify a non-test database: " + c.getCatalog());
            }
        }

        AuthController auth = new AuthController();
        UserRepository users = new UserRepository();
        VolunteerRepository volunteers = new VolunteerRepository();
        NotificationRepository notifications = new NotificationRepository();
        AdminService adminService = new AdminService();
        AuditLogRepository auditRepo = new AuditLogRepository();

        Area area = new AreaRepository().findAll().get(0);
        EventType eventType = new EventTypeRepository().findAll().get(0);
        FoodCategory category = new FoodCategoryRepository().findAll().get(0);
        Unit unit = new UnitRepository().findAll().get(0);

        // Seed test users
        Donor donor = new Donor();
        donor.setName("Cmd Donor");
        donor.changeEmail("cmddonor@test.local");
        donor.setArea(area);
        auth.register(donor, "secret123");

        Volunteer vol = new Volunteer();
        vol.setName("Cmd Volunteer");
        vol.changeEmail("cmdvol@test.local");
        vol.setArea(area);
        auth.register(vol, "secret123");
        volunteers.updateProfile(vol.getId(), "Daily", true, area.getId(), List.of(), List.of());

        Admin superAdmin = new Admin();
        superAdmin.setName("Cmd Super Admin");
        superAdmin.changeEmail("cmdadmin@test.local");
        superAdmin.setArea(area);
        superAdmin.setPasswordHash(users.findByEmail("cmddonor@test.local").getPasswordHash());
        users.add(superAdmin);
        for (AdminPermission p : AdminPermission.values()) {
            adminService.addPermission(superAdmin.getId(), p.key());
        }

        Admin limitedAdmin = new Admin();
        limitedAdmin.setName("Cmd Limited Admin");
        limitedAdmin.changeEmail("cmdadmin2@test.local");
        limitedAdmin.setArea(area);
        limitedAdmin.setPasswordHash(users.findByEmail("cmddonor@test.local").getPasswordHash());
        users.add(limitedAdmin);
        adminService.addPermission(limitedAdmin.getId(), AdminPermission.MANAGE_EVENTS.key());

        // Log in as superAdmin
        auth.login("cmdadmin@test.local", "secret123");
        EventController events = new EventController(auth);
        UserController userController = new UserController(auth);
        AdminController adminController = new AdminController(auth);
        PickupController pickups = new PickupController(auth);
        CommandInvoker invoker = new CommandInvoker(auth, auditRepo);

        // Create base event and register volunteer
        Event base = new Event();
        base.setTitle("Original Drive");
        base.setDescription("Initial description");
        base.reschedule(LocalDateTime.now().plusDays(5).withNano(0));
        base.setLocation("Main Square");
        base.setType(eventType);
        int eventId = Math.toIntExact(events.createEvent(base));
        events.registerVolunteer(eventId, vol.getId());
        int regId = events.listRegistrationsForEvent(eventId).get(0).getId();

        // 1. UpdateEventCommand: execute -> undo
        Event updated = new Event();
        updated.setTitle("Renamed Drive");
        updated.setDescription("Updated description");
        updated.reschedule(base.getDate().plusDays(1));
        updated.setLocation("City Hall");
        updated.setType(eventType);
        invoker.execute(new UpdateEventCommand(events, eventId, updated));
        check("Renamed Drive".equals(events.getEvent(eventId).getTitle()), "UpdateEventCommand should persist new title");
        check("City Hall".equals(events.getEvent(eventId).getLocation()), "UpdateEventCommand should persist new location");
        check(invoker.canUndo() && invoker.undoDepth() == 1, "Undo stack should have 1 command");

        invoker.undoLast();
        check("Original Drive".equals(events.getEvent(eventId).getTitle()), "Undo should restore original title");
        check("Main Square".equals(events.getEvent(eventId).getLocation()), "Undo should restore original location");
        check(!invoker.canUndo(), "Undo stack should be empty after undoing the only command");

        // Re-apply update so subsequent commands operate on the updated event
        invoker.execute(new UpdateEventCommand(events, eventId, updated));
        check("Renamed Drive".equals(events.getEvent(eventId).getTitle()), "Re-executing UpdateEventCommand should persist new title");

        // 2. CancelEventCommand: execute -> reject duplicate -> undo (reopen)
        int notifBeforeCancel = notifications.findByRecipient(vol.getId()).size();
        invoker.execute(new CancelEventCommand(events, eventId, "Renamed Drive"));
        check(events.getEvent(eventId).isCancelled(), "CancelEventCommand should mark event CANCELLED");
        check(notifications.findByRecipient(vol.getId()).size() > notifBeforeCancel,
                "Cancel should notify registered volunteers");

        int depthBeforeDup = invoker.undoDepth();
        expects(IllegalStateException.class,
                () -> invoker.execute(new CancelEventCommand(events, eventId, "Renamed Drive")),
                "Cancelling an already-cancelled event should fail without pushing to undo stack");
        check(invoker.undoDepth() == depthBeforeDup, "Failed duplicate cancel must not push onto undo stack");

        invoker.undoLast();
        check(!events.getEvent(eventId).isCancelled(), "Undo CancelEventCommand should reopen event to SCHEDULED");

        // 3. MarkAttendanceCommand: transactional attendance + hours credit -> undo rollback
        double hoursBefore = volunteers.findById(vol.getId()).getTotalHours();
        int entriesBefore = volunteers.findHours(vol.getId()).size();
        invoker.execute(new MarkAttendanceCommand(events, regId, EventRegistration.ATTENDED, 4.5));
        check(EventRegistration.ATTENDED.equals(events.getRegistration(regId).getAttendanceStatus()),
                "MarkAttendanceCommand should mark ATTENDED");
        check(Math.abs(volunteers.findById(vol.getId()).getTotalHours() - (hoursBefore + 4.5)) < 0.001,
                "MarkAttendanceCommand should credit 4.5 volunteer hours");
        check(volunteers.findHours(vol.getId()).size() == entriesBefore + 1,
                "MarkAttendanceCommand should insert volunteer_hours entry");

        invoker.undoLast();
        check(EventRegistration.REGISTERED.equals(events.getRegistration(regId).getAttendanceStatus()),
                "Undo MarkAttendanceCommand should restore REGISTERED status");
        check(Math.abs(volunteers.findById(vol.getId()).getTotalHours() - hoursBefore) < 0.001,
                "Undo MarkAttendanceCommand should deduct credited hours");
        check(volunteers.findHours(vol.getId()).size() == entriesBefore,
                "Undo MarkAttendanceCommand should remove volunteer_hours entry");

        // 4. AnnounceEventCommand & SendEventReminderCommand: audited but NOT undoable
        int depthBeforeAnnounce = invoker.undoDepth();
        int auditBeforeAnnounce = auditRepo.findRecent(100).size();
        invoker.execute(new AnnounceEventCommand(events, eventId, "Renamed Drive", "Bring reusable bags"));
        check(invoker.undoDepth() == depthBeforeAnnounce, "Non-undoable AnnounceEventCommand must not enter undoStack");
        check(auditRepo.findRecent(100).size() == auditBeforeAnnounce + 1,
                "AnnounceEventCommand must still be recorded in audit_logs");

        SendEventReminderCommand reminderCmd = new SendEventReminderCommand(events, eventId, "Renamed Drive", "IN_APP");
        invoker.execute(reminderCmd);
        check(reminderCmd.getDeliveredCount() == 1, "SendEventReminderCommand should deliver to registered volunteer");
        check(invoker.undoDepth() == depthBeforeAnnounce, "Non-undoable SendEventReminderCommand must not enter undoStack");
        check(auditRepo.findRecent(100).size() == auditBeforeAnnounce + 2,
                "SendEventReminderCommand must still be recorded in audit_logs");

        // 5. ToggleUserActiveCommand: execute -> undo
        invoker.execute(new ToggleUserActiveCommand(userController, donor.getId(), false));
        check(!userController.getUser(donor.getId()).isActive(), "ToggleUserActiveCommand should deactivate donor");
        invoker.undoLast();
        check(userController.getUser(donor.getId()).isActive(), "Undo ToggleUserActiveCommand should reactivate donor");

        // 6. GrantPermissionCommand & RevokePermissionCommand
        invoker.execute(new GrantPermissionCommand(adminController, limitedAdmin.getId(), AdminPermission.VIEW_REPORTS.key()));
        check(adminController.getPermissions(limitedAdmin.getId()).contains(AdminPermission.VIEW_REPORTS.key()),
                "GrantPermissionCommand should grant VIEW_REPORTS");
        invoker.undoLast();
        check(!adminController.getPermissions(limitedAdmin.getId()).contains(AdminPermission.VIEW_REPORTS.key()),
                "Undo GrantPermissionCommand should revoke VIEW_REPORTS");

        invoker.execute(new RevokePermissionCommand(adminController, limitedAdmin.getId(), AdminPermission.MANAGE_EVENTS.key()));
        check(!adminController.getPermissions(limitedAdmin.getId()).contains(AdminPermission.MANAGE_EVENTS.key()),
                "RevokePermissionCommand should revoke MANAGE_EVENTS");
        invoker.undoLast();
        check(adminController.getPermissions(limitedAdmin.getId()).contains(AdminPermission.MANAGE_EVENTS.key()),
                "Undo RevokePermissionCommand should restore MANAGE_EVENTS");

        // 6b. MacroCommand: bulk grant permission preset + transaction-style audit log + undo + atomic partial-failure rollback
        int depthBeforeMacro = invoker.undoDepth();
        int auditBeforeMacro = auditRepo.findRecent(200).size();
        MacroCommand presetMacro = new MacroCommand(
                "GrantPermissionPreset",
                "Grant Operations preset to limitedAdmin",
                List.of(
                        new GrantPermissionCommand(adminController, limitedAdmin.getId(), AdminPermission.MANAGE_VOLUNTEERS.key()),
                        new GrantPermissionCommand(adminController, limitedAdmin.getId(), AdminPermission.SEND_BROADCASTS.key()),
                        new GrantPermissionCommand(adminController, limitedAdmin.getId(), AdminPermission.VIEW_REPORTS.key())));
        invoker.execute(presetMacro);
        check(invoker.undoDepth() == depthBeforeMacro + 1, "MacroCommand counts as 1 entry on undoStack");
        check(adminController.hasPermission(limitedAdmin.getId(), AdminPermission.MANAGE_VOLUNTEERS.key())
                && adminController.hasPermission(limitedAdmin.getId(), AdminPermission.SEND_BROADCASTS.key())
                && adminController.hasPermission(limitedAdmin.getId(), AdminPermission.VIEW_REPORTS.key()),
                "MacroCommand should grant all 3 preset permissions");
        List<AuditLogEntry> afterMacroExec = auditRepo.findRecent(200);
        check(afterMacroExec.size() == auditBeforeMacro + 5,
                "MacroCommand execute should log BEGIN + 3 sub-commands + COMMITTED");
        check("COMMITTED GrantPermissionPreset".equals(afterMacroExec.get(0).getDescription())
                && AuditLogEntry.EXECUTE.equals(afterMacroExec.get(0).getStatus()),
                "MacroCommand execute should end with COMMITTED + macroName");
        check(afterMacroExec.subList(1, 4).stream().allMatch(
                e -> "GrantPermission".equals(e.getCommandName()) && AuditLogEntry.EXECUTE.equals(e.getStatus())),
                "MacroCommand execute should log each sub-command individually");
        check("BEGIN GrantPermissionPreset".equals(afterMacroExec.get(4).getDescription())
                && AuditLogEntry.EXECUTE.equals(afterMacroExec.get(4).getStatus()),
                "MacroCommand execute should start with BEGIN + macroName");

        int auditBeforeMacroUndo = afterMacroExec.size();
        invoker.undoLast();
        check(!adminController.hasPermission(limitedAdmin.getId(), AdminPermission.MANAGE_VOLUNTEERS.key())
                && !adminController.hasPermission(limitedAdmin.getId(), AdminPermission.SEND_BROADCASTS.key())
                && !adminController.hasPermission(limitedAdmin.getId(), AdminPermission.VIEW_REPORTS.key()),
                "Single Undo of MacroCommand should revoke all 3 preset permissions in reverse order");
        List<AuditLogEntry> afterMacroUndo = auditRepo.findRecent(200);
        check(afterMacroUndo.size() == auditBeforeMacroUndo + 5,
                "MacroCommand undo should log BEGIN UNDO + 3 sub-commands + COMMITTED UNDO");
        check("COMMITTED UNDO GrantPermissionPreset".equals(afterMacroUndo.get(0).getDescription())
                && AuditLogEntry.UNDO.equals(afterMacroUndo.get(0).getStatus()),
                "MacroCommand undo should end with COMMITTED UNDO + macroName");
        check("BEGIN UNDO GrantPermissionPreset".equals(afterMacroUndo.get(4).getDescription())
                && AuditLogEntry.UNDO.equals(afterMacroUndo.get(4).getStatus()),
                "MacroCommand undo should start with BEGIN UNDO + macroName");

        // Partial failure inside MacroCommand rolls back step #1 automatically and logs BEGIN -> step 1 -> ROLLED_BACK
        int auditBeforeFailMacro = afterMacroUndo.size();
        MacroCommand failingMacro = new MacroCommand(
                "FailingPreset",
                "Step 1 grants MANAGE_LOOKUPS, Step 2 fails on duplicate MANAGE_EVENTS",
                List.of(
                        new GrantPermissionCommand(adminController, limitedAdmin.getId(), AdminPermission.MANAGE_LOOKUPS.key()),
                        new GrantPermissionCommand(adminController, limitedAdmin.getId(), AdminPermission.MANAGE_EVENTS.key())));
        expects(IllegalStateException.class, () -> invoker.execute(failingMacro),
                "MacroCommand should fail when a sub-command throws");
        check(!adminController.hasPermission(limitedAdmin.getId(), AdminPermission.MANAGE_LOOKUPS.key()),
                "Failed MacroCommand must automatically roll back earlier sub-commands");
        check(invoker.undoDepth() == depthBeforeMacro,
                "Failed MacroCommand must not be pushed onto undoStack");
        List<AuditLogEntry> afterFailMacro = auditRepo.findRecent(200);
        check(afterFailMacro.size() == auditBeforeFailMacro + 3,
                "Failed MacroCommand should log BEGIN + completed step 1 + ROLLED_BACK");
        check("ROLLED_BACK FailingPreset".equals(afterFailMacro.get(0).getDescription())
                && AuditLogEntry.UNDO.equals(afterFailMacro.get(0).getStatus()),
                "Failed MacroCommand should end with ROLLED_BACK + macroName");
        check("GrantPermission".equals(afterFailMacro.get(1).getCommandName())
                && AuditLogEntry.EXECUTE.equals(afterFailMacro.get(1).getStatus()),
                "Completed sub-command before failure should be logged");
        check("BEGIN FailingPreset".equals(afterFailMacro.get(2).getDescription())
                && AuditLogEntry.EXECUTE.equals(afterFailMacro.get(2).getStatus()),
                "Failed MacroCommand should start with BEGIN + macroName");

        // 7. AssignVolunteerCommand & UnassignVolunteerCommand (using PickupController)
        DonationDetails details = new DonationDetails();
        details.setDonor(donor);
        details.setArea(area);
        details.setPickupWindow("Tomorrow 10:00");
        details.setExpiryDate(LocalDate.now().plusDays(3));
        FoodItem item = new FoodItem();
        item.setName("Bread");
        item.setQuantity(5.0);
        item.setCategory(category);
        item.setUnit(unit);
        item.setExpiryDate(LocalDate.now().plusDays(3));
        details.setItems(List.of(item));
        new DonationController().createDonation("food", details);
        List<PickupTask> pendingTasks = pickups.listTasks();
        check(!pendingTasks.isEmpty(), "Food donation should create a pending pickup task");
        int taskId = pendingTasks.get(0).getId();

        invoker.execute(new AssignVolunteerCommand(pickups, taskId, vol.getId()));
        check(pickups.listMine(vol.getId()).stream().anyMatch(t -> t.getId() == taskId),
                "AssignVolunteerCommand should assign pickup task to volunteer");
        invoker.undoLast();
        check(pickups.listMine(vol.getId()).stream().noneMatch(t -> t.getId() == taskId),
                "Undo AssignVolunteerCommand should release pickup task back to PENDING");

        invoker.execute(new AssignVolunteerCommand(pickups, taskId, vol.getId()));
        invoker.execute(new UnassignVolunteerCommand(pickups, taskId, vol.getId()));
        check(pickups.listMine(vol.getId()).stream().noneMatch(t -> t.getId() == taskId),
                "UnassignVolunteerCommand should unassign volunteer from pickup task");
        invoker.undoLast();
        check(pickups.listMine(vol.getId()).stream().anyMatch(t -> t.getId() == taskId),
                "Undo UnassignVolunteerCommand should re-assign volunteer to pickup task");

        // 8. Proxy + Command collaboration: limited admin without MANAGE_USERS is blocked BEFORE stack push or audit log
        auth.logout();
        auth.login("cmdadmin2@test.local", "secret123");
        CommandInvoker limitedInvoker = new CommandInvoker(auth, auditRepo);
        UserController limitedUsers = new UserController(auth);
        int auditBeforeDenied = auditRepo.findRecent(200).size();

        expects(SecurityException.class,
                () -> limitedInvoker.execute(new ToggleUserActiveCommand(limitedUsers, donor.getId(), false)),
                "Limited admin lacking MANAGE_USERS must be blocked by Proxy/AccessGuard");
        check(!limitedInvoker.canUndo(), "Denied command must NOT be pushed to undoStack");
        check(auditRepo.findRecent(200).size() == auditBeforeDenied,
                "Denied command must NOT insert an EXECUTE audit row");

        // 9. Verify PostgreSQL audit_logs contains both EXECUTE and UNDO rows with actor metadata
        List<AuditLogEntry> logs = auditRepo.findByActor(superAdmin.getId());
        check(logs.stream().anyMatch(l -> AuditLogEntry.EXECUTE.equals(l.getStatus()) && "CancelEvent".equals(l.getCommandName())),
                "audit_logs should contain CancelEvent EXECUTE entry");
        check(logs.stream().anyMatch(l -> AuditLogEntry.UNDO.equals(l.getStatus()) && "CancelEvent".equals(l.getCommandName())),
                "audit_logs should contain CancelEvent UNDO entry");
        check(logs.stream().anyMatch(l -> AuditLogEntry.UNDO.equals(l.getStatus()) && "MarkAttendance".equals(l.getCommandName())),
                "audit_logs should contain MarkAttendance UNDO entry");
        Command top = invoker.getUndoStackSnapshot().get(0);
        check(top != null && !top.getDescription().isBlank(), "Invoker snapshot should expose top command description");

        System.out.println("PASS: " + assertions + " Command Pattern assertions.");
    }
}
