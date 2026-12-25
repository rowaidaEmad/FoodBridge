import java.sql.Connection;
import java.util.Set;

import foodbridge.controllers.AdminController;
import foodbridge.controllers.AuthController;
import foodbridge.models.enums.AdminPermission;
import foodbridge.models.lookups.Area;
import foodbridge.models.users.Admin;
import foodbridge.models.users.Donor;
import foodbridge.patterns.singleton.DatabaseManager;
import foodbridge.repositories.AreaRepository;
import foodbridge.repositories.UserRepository;
import foodbridge.services.AdminService;

/**
 * Integration tests for AdminServiceProxy (Protection Proxy).
 * Run via: python3 tests/run-proxy-tests.py --test-class AdminServiceProxyTest --module adminproxy
 */
public class AdminServiceProxyTest {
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
            if (!"foodbridge_adminproxy_test".equals(c.getCatalog())) {
                throw new IllegalStateException("Refusing to modify a non-test database: " + c.getCatalog());
            }
        }

        AuthController auth = new AuthController();
        UserRepository users = new UserRepository();
        AdminService directAdmin = new AdminService(); // setup helper (RealSubject)
        Area area = new AreaRepository().findAll().get(0);

        // Seed accounts (all password = "secret123")
        Donor donor = new Donor();
        donor.setName("Test Donor");
        donor.changeEmail("adonor@test.local");
        donor.setArea(area);
        auth.register(donor, "secret123");
        String passwordHash = users.findByEmail("adonor@test.local").getPasswordHash();

        Admin superAdmin = new Admin();
        superAdmin.setName("Super Admin");
        superAdmin.changeEmail("super@test.local");
        superAdmin.setArea(area);
        superAdmin.setPasswordHash(passwordHash);
        users.add(superAdmin);
        directAdmin.addPermission(superAdmin.getId(), AdminPermission.MANAGE_PERMISSIONS.key());

        Admin limitedAdmin = new Admin();
        limitedAdmin.setName("Limited Admin");
        limitedAdmin.changeEmail("limited@test.local");
        limitedAdmin.setArea(area);
        limitedAdmin.setPasswordHash(passwordHash);
        users.add(limitedAdmin);
        directAdmin.addPermission(limitedAdmin.getId(), AdminPermission.MANAGE_EVENTS.key());

        // Proxy-backed controller
        AdminController protectedAdmin = new AdminController(auth);

        // 1. Logged-out caller is denied everything
        denies(() -> protectedAdmin.isAdmin(superAdmin.getId()), "Logged-out user cannot call isAdmin");
        denies(() -> protectedAdmin.getPermissions(superAdmin.getId()), "Logged-out user cannot read permissions");
        denies(() -> protectedAdmin.addPermission(limitedAdmin.getId(), "VIEW_REPORTS"),
                "Logged-out user cannot add permissions");

        // 2. Non-admin (Donor) can call isAdmin, but cannot read/modify any admin permissions
        auth.login("adonor@test.local", "secret123");
        check(protectedAdmin.isAdmin(superAdmin.getId()), "Logged-in donor can check isAdmin");
        denies(() -> protectedAdmin.getPermissions(superAdmin.getId()), "Donor cannot read admin permissions");
        denies(() -> protectedAdmin.hasPermission(superAdmin.getId(), "MANAGE_EVENTS"),
                "Donor cannot check admin permissions");
        denies(() -> protectedAdmin.addPermission(limitedAdmin.getId(), "VIEW_REPORTS"),
                "Donor cannot add permissions");
        denies(() -> protectedAdmin.removePermission(limitedAdmin.getId(), "MANAGE_EVENTS"),
                "Donor cannot remove permissions");
        auth.logout();

        // 3. Limited Admin (has MANAGE_EVENTS, NOT MANAGE_PERMISSIONS)
        auth.login("limited@test.local", "secret123");
        // Allowed: reading OWN permissions
        check(protectedAdmin.getPermissions(limitedAdmin.getId()).equals(Set.of("MANAGE_EVENTS")),
                "Limited admin can view own permissions");
        check(protectedAdmin.hasPermission(limitedAdmin.getId(), "MANAGE_EVENTS"),
                "Limited admin can check own permission");
        check(protectedAdmin.hasAnyPermission(limitedAdmin.getId(), Set.of("MANAGE_EVENTS", "VIEW_REPORTS")),
                "Limited admin can check own hasAnyPermission");
        check(protectedAdmin.getPermissionCount(limitedAdmin.getId()) == 1,
                "Limited admin can check own permission count");
        check(protectedAdmin.listAdmins().size() == 1
                && protectedAdmin.listAdmins().get(0).getId() == limitedAdmin.getId(),
                "Limited admin without MANAGE_PERMISSIONS only lists self in listAdmins()");

        // Denied: modifying own permissions, modifying other admins, or inspecting other admins
        denies(() -> protectedAdmin.addPermission(limitedAdmin.getId(), "VIEW_REPORTS"),
                "Limited admin cannot grant self new permissions");
        denies(() -> protectedAdmin.removePermission(limitedAdmin.getId(), "MANAGE_EVENTS"),
                "Limited admin cannot remove own permissions without MANAGE_PERMISSIONS");
        denies(() -> protectedAdmin.getPermissions(superAdmin.getId()),
                "Limited admin cannot inspect another admin's permissions");
        denies(() -> protectedAdmin.addPermission(superAdmin.getId(), "VIEW_REPORTS"),
                "Limited admin cannot modify another admin's permissions");
        auth.logout();

        // 4. Super Admin (has MANAGE_PERMISSIONS)
        auth.login("super@test.local", "secret123");
        check(protectedAdmin.listAdmins().size() == 2,
                "Admin with MANAGE_PERMISSIONS can list all admin accounts");
        check(protectedAdmin.getPermissions(limitedAdmin.getId()).contains("MANAGE_EVENTS"),
                "Admin with MANAGE_PERMISSIONS can inspect another admin");
        check(protectedAdmin.addPermission(limitedAdmin.getId(), AdminPermission.VIEW_REPORTS.key()),
                "Admin with MANAGE_PERMISSIONS can grant permissions");
        check(protectedAdmin.getPermissionCount(limitedAdmin.getId()) == 2,
                "Granted permission is persisted");
        check(protectedAdmin.removePermission(limitedAdmin.getId(), AdminPermission.VIEW_REPORTS.key()),
                "Admin with MANAGE_PERMISSIONS can revoke permissions");
        check(protectedAdmin.getPermissionCount(limitedAdmin.getId()) == 1,
                "Revoked permission is removed");

        // 5. Revoking MANAGE_PERMISSIONS immediately blocks further mutations
        check(protectedAdmin.removePermission(superAdmin.getId(), AdminPermission.MANAGE_PERMISSIONS.key()),
                "Super admin revokes MANAGE_PERMISSIONS");
        denies(() -> protectedAdmin.addPermission(limitedAdmin.getId(), "MANAGE_USERS"),
                "Blocked immediately after MANAGE_PERMISSIONS is revoked");
        denies(() -> protectedAdmin.getPermissions(limitedAdmin.getId()),
                "Cannot inspect other admin after MANAGE_PERMISSIONS is revoked");

        System.out.println("PASS: " + assertions + " AdminServiceProxy protection assertions.");
        System.exit(0);
    }
}
