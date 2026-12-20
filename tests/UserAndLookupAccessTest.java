import java.sql.Connection;

import foodbridge.controllers.AuthController;
import foodbridge.controllers.LookupController;
import foodbridge.controllers.UserController;
import foodbridge.models.enums.AdminPermission;
import foodbridge.models.lookups.Area;
import foodbridge.models.lookups.EventType;
import foodbridge.models.users.Admin;
import foodbridge.models.users.Donor;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.singleton.DatabaseManager;
import foodbridge.repositories.AreaRepository;
import foodbridge.repositories.UserRepository;
import foodbridge.services.AdminService;

/**
 * Integration tests for UserController (MANAGE_USERS + self edits)
 * and LookupController (MANAGE_LOOKUPS on mutations, active user on reads).
 * Run via: python3 tests/run-proxy-tests.py --test-class UserAndLookupAccessTest --module userlookup
 */
public class UserAndLookupAccessTest {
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
            if (!"foodbridge_userlookup_test".equals(c.getCatalog())) {
                throw new IllegalStateException("Refusing to modify a non-test database: " + c.getCatalog());
            }
        }

        AuthController auth = new AuthController();
        UserRepository users = new UserRepository();
        AdminService adminService = new AdminService();
        Area starterArea = new AreaRepository().findAll().get(0);

        // Seed accounts (password = "secret123")
        Donor donor = new Donor();
        donor.setName("Access Donor");
        donor.changeEmail("udonor@test.local");
        donor.setArea(starterArea);
        auth.register(donor, "secret123");
        String hash = users.findByEmail("udonor@test.local").getPasswordHash();

        Volunteer volunteer = new Volunteer();
        volunteer.setName("Access Volunteer");
        volunteer.changeEmail("uvol@test.local");
        volunteer.setArea(starterArea);
        auth.register(volunteer, "secret123");

        Admin admin = new Admin();
        admin.setName("Access Admin");
        admin.changeEmail("uadmin@test.local");
        admin.setArea(starterArea);
        admin.setPasswordHash(hash);
        users.add(admin);

        UserController userController = new UserController(auth);
        LookupController lookupController = new LookupController(auth);

        // 1. Logged-out caller is denied everything
        denies(userController::listUsers, "Logged-out user cannot list users");
        denies(() -> userController.updateContactInfo(donor.getId(), "0100", "Addr"), "Logged-out user cannot edit profile");
        denies(lookupController::listAreas, "Logged-out user cannot list areas");
        denies(() -> lookupController.addArea(new Area(0, "Luxor", "East")), "Logged-out user cannot add area");

        // 2. Donor can edit own contact/email and read lookups, but cannot manage other users or mutate lookups
        auth.login("udonor@test.local", "secret123");
        userController.updateContactInfo(donor.getId(), "0100999", "Nasr City");
        check("0100999".equals(users.findById(donor.getId()).getPhone()), "Donor can update own contact info");
        userController.changeEmail(donor.getId(), "udonor2@test.local");
        check("udonor2@test.local".equals(users.findById(donor.getId()).getEmail()), "Donor can change own email");

        denies(() -> userController.updateContactInfo(volunteer.getId(), "0111", "Hack"),
                "Donor cannot edit another user's profile");
        denies(userController::listUsers, "Donor cannot list all users");
        denies(() -> userController.setActive(volunteer.getId(), false), "Donor cannot deactivate another user");

        check(!lookupController.listAreas().isEmpty(), "Logged-in donor can read lookup lists");
        denies(() -> lookupController.addArea(new Area(0, "Aswan", "Center")), "Donor cannot add areas");
        denies(() -> lookupController.addEventType(new EventType(0, "HackType")), "Donor cannot add event types");
        auth.logout();

        // 3. Admin WITHOUT MANAGE_USERS / MANAGE_LOOKUPS is denied mutations & user listing
        auth.login("uadmin@test.local", "secret123");
        denies(userController::listUsers, "Admin without MANAGE_USERS cannot list users");
        denies(() -> userController.setActive(volunteer.getId(), false),
                "Admin without MANAGE_USERS cannot deactivate users");
        denies(() -> userController.updateContactInfo(volunteer.getId(), "0122", "NoPerm"),
                "Admin without MANAGE_USERS cannot edit other users");
        check(!lookupController.listAreas().isEmpty(), "Admin without MANAGE_LOOKUPS can still read lookups");
        denies(() -> lookupController.addArea(new Area(0, "Luxor", "East Bank")),
                "Admin without MANAGE_LOOKUPS cannot add areas");

        // 4. Grant MANAGE_USERS -> User management succeeds (but lookups still blocked!)
        adminService.addPermission(admin.getId(), AdminPermission.MANAGE_USERS.key());
        check(userController.listUsers().size() >= 3, "Admin with MANAGE_USERS can list users");
        userController.updateContactInfo(volunteer.getId(), "0122333", "Maadi");
        check("0122333".equals(users.findById(volunteer.getId()).getPhone()),
                "Admin with MANAGE_USERS can edit other users");
        userController.setActive(volunteer.getId(), false);
        check(!users.findById(volunteer.getId()).isActive(), "Admin with MANAGE_USERS can deactivate user");
        userController.setActive(volunteer.getId(), true);
        check(users.findById(volunteer.getId()).isActive(), "Admin with MANAGE_USERS can reactivate user");
        denies(() -> lookupController.addArea(new Area(0, "Luxor", "East Bank")),
                "MANAGE_USERS does not grant MANAGE_LOOKUPS");

        // 5. Grant MANAGE_LOOKUPS -> Lookup CRUD succeeds
        adminService.addPermission(admin.getId(), AdminPermission.MANAGE_LOOKUPS.key());
        Area luxor = new Area(0, " Luxor ", " East Bank ");
        lookupController.addArea(luxor);
        check(luxor.getId() > 0, "Admin with MANAGE_LOOKUPS can add area");
        lookupController.updateArea(new Area(luxor.getId(), "Luxor", "West Bank"));
        check(lookupController.listAreas().stream().anyMatch(a -> a.getId() == luxor.getId() && "West Bank".equals(a.getDistrict())),
                "Admin with MANAGE_LOOKUPS can update area");
        lookupController.deleteArea(luxor.getId());
        check(lookupController.listAreas().stream().noneMatch(a -> a.getId() == luxor.getId()),
                "Admin with MANAGE_LOOKUPS can delete area");

        // 6. Revoking MANAGE_LOOKUPS immediately blocks again
        adminService.removePermission(admin.getId(), AdminPermission.MANAGE_LOOKUPS.key());
        denies(() -> lookupController.addEventType(new EventType(0, "BlockedType")),
                "Admin is blocked immediately after MANAGE_LOOKUPS is revoked");

        System.out.println("PASS: " + assertions + " UserController & LookupController access assertions.");
        System.exit(0);
    }
}
