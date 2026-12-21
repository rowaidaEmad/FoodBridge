import java.sql.Connection;
import java.util.Set;

import foodbridge.controllers.AdminController;
import foodbridge.controllers.AuthController;
import foodbridge.models.enums.AdminPermission;
import foodbridge.models.lookups.Area;
import foodbridge.models.users.Admin;
import foodbridge.models.users.Donor;
import foodbridge.patterns.command.CommandInvoker;
import foodbridge.patterns.command.GrantPermissionCommand;
import foodbridge.patterns.proxy.AdminOperations;
import foodbridge.patterns.proxy.AdminServiceProxy;
import foodbridge.patterns.proxy.remote.AdminGrpcServer;
import foodbridge.patterns.proxy.remote.AdminOperationsFactory;
import foodbridge.patterns.proxy.remote.RemoteAdminServiceProxy;
import foodbridge.patterns.singleton.DatabaseManager;
import foodbridge.repositories.AreaRepository;
import foodbridge.repositories.UserRepository;
import foodbridge.services.AdminService;

/**
 * End-to-end integration tests for RemoteAdminServiceProxy (gRPC Remote Proxy)
 * stacked with AdminServiceProxy (Protection Proxy) and CommandInvoker.
 *
 * Run via: python3 tests/run-proxy-tests.py --test-class RemoteAdminProxyTest --module remoteproxy
 */
public class RemoteAdminProxyTest {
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
        AdminService localAdminService = new AdminService();
        Area area = new AreaRepository().findAll().get(0);

        // Seed donor + 2 admins
        Donor donor = new Donor();
        donor.setName("Remote Donor");
        donor.changeEmail("rdonor@test.local");
        donor.setArea(area);
        auth.register(donor, "secret123");

        Admin superAdmin = new Admin();
        superAdmin.setName("Remote Super Admin");
        superAdmin.changeEmail("radmin@test.local");
        superAdmin.setArea(area);
        superAdmin.setPasswordHash(users.findByEmail("rdonor@test.local").getPasswordHash());
        users.add(superAdmin);
        localAdminService.addPermission(superAdmin.getId(), AdminPermission.MANAGE_PERMISSIONS.key());
        localAdminService.addPermission(superAdmin.getId(), AdminPermission.MANAGE_EVENTS.key());

        Admin limitedAdmin = new Admin();
        limitedAdmin.setName("Remote Limited Admin");
        limitedAdmin.changeEmail("radmin2@test.local");
        limitedAdmin.setArea(area);
        limitedAdmin.setPasswordHash(users.findByEmail("rdonor@test.local").getPasswordHash());
        users.add(limitedAdmin);
        localAdminService.addPermission(limitedAdmin.getId(), AdminPermission.MANAGE_EVENTS.key());

        // Start a real gRPC AdminGrpcServer on an ephemeral localhost port
        AdminGrpcServer server = new AdminGrpcServer(0);
        int port = server.start();
        RemoteAdminServiceProxy remoteProxy = new RemoteAdminServiceProxy("localhost", port);

        try {
            // 1. Direct Remote Proxy RPC tests (all 8 AdminOperations methods over HTTP/2 + Protobuf)
            check(remoteProxy.isAdmin(superAdmin.getId()), "Remote isAdmin should return true for superAdmin");
            check(!remoteProxy.isAdmin(donor.getId()), "Remote isAdmin should return false for donor");
            check(remoteProxy.hasPermission(superAdmin.getId(), AdminPermission.MANAGE_PERMISSIONS.key()),
                    "Remote hasPermission should return true for granted permission");
            check(!remoteProxy.hasPermission(limitedAdmin.getId(), AdminPermission.MANAGE_PERMISSIONS.key()),
                    "Remote hasPermission should return false for missing permission");
            check(remoteProxy.getPermissionCount(superAdmin.getId()) == 2,
                    "Remote getPermissionCount should return 2");
            check(remoteProxy.hasAnyPermission(limitedAdmin.getId(),
                    Set.of(AdminPermission.VIEW_REPORTS.key(), AdminPermission.MANAGE_EVENTS.key())),
                    "Remote hasAnyPermission should return true when one matches");
            check(!remoteProxy.hasAnyPermission(limitedAdmin.getId(),
                    Set.of(AdminPermission.VIEW_REPORTS.key(), AdminPermission.MANAGE_USERS.key())),
                    "Remote hasAnyPermission should return false when none match");

            check(remoteProxy.addPermission(limitedAdmin.getId(), AdminPermission.VIEW_REPORTS.key()),
                    "Remote addPermission should persist new permission");
            check(!remoteProxy.addPermission(limitedAdmin.getId(), AdminPermission.VIEW_REPORTS.key()),
                    "Remote addPermission should return false on duplicate");
            check(remoteProxy.getPermissions(limitedAdmin.getId()).contains(AdminPermission.VIEW_REPORTS.key()),
                    "Remote getPermissions should include newly added permission");

            Admin loaded = new Admin();
            loaded.setId(limitedAdmin.getId());
            remoteProxy.loadPermissions(loaded);
            check(loaded.getPermissions().contains(AdminPermission.VIEW_REPORTS.key()),
                    "Remote loadPermissions should populate Admin model");

            check(remoteProxy.removePermission(limitedAdmin.getId(), AdminPermission.VIEW_REPORTS.key()),
                    "Remote removePermission should remove permission");
            check(!remoteProxy.hasPermission(limitedAdmin.getId(), AdminPermission.VIEW_REPORTS.key()),
                    "Removed permission should no longer exist");

            // 2. Remote error propagation (INVALID_ARGUMENT -> IllegalArgumentException)
            expects(IllegalArgumentException.class,
                    () -> remoteProxy.addPermission(donor.getId(), AdminPermission.MANAGE_EVENTS.key()),
                    "Non-admin ID should map gRPC INVALID_ARGUMENT to IllegalArgumentException");
            expects(IllegalArgumentException.class,
                    () -> remoteProxy.addPermission(superAdmin.getId(), "   "),
                    "Blank permission should map gRPC INVALID_ARGUMENT to IllegalArgumentException");

            // 3. Stacked Proxies: AdminServiceProxy (Protection) -> RemoteAdminServiceProxy (Remote) -> gRPC Server
            AdminOperations stacked = new AdminServiceProxy(remoteProxy, auth);

            expects(SecurityException.class, () -> stacked.isAdmin(superAdmin.getId()),
                    "Logged-out user blocked by Protection Proxy before remote call");

            auth.login("rdonor@test.local", "secret123");
            expects(SecurityException.class, () -> stacked.getPermissions(superAdmin.getId()),
                    "Donor blocked by Protection Proxy");
            auth.logout();

            auth.login("radmin2@test.local", "secret123");
            check(stacked.getPermissions(limitedAdmin.getId()).contains(AdminPermission.MANAGE_EVENTS.key()),
                    "Limited admin may inspect own permissions via stacked Protection + Remote Proxy");
            expects(SecurityException.class,
                    () -> stacked.addPermission(limitedAdmin.getId(), AdminPermission.MANAGE_USERS.key()),
                    "Limited admin without MANAGE_PERMISSIONS blocked from granting");
            auth.logout();

            // 4. Opt-in Factory mode + CommandInvoker (GrantPermission + Undo) over gRPC!
            System.setProperty("foodbridge.remote.admin.host", "localhost");
            System.setProperty("foodbridge.remote.admin.port", String.valueOf(port));
            try {
                check(AdminOperationsFactory.isRemoteMode(), "Factory should report remote mode enabled");
                auth.login("radmin@test.local", "secret123");
                AdminController remoteController = new AdminController(auth);
                CommandInvoker invoker = new CommandInvoker(auth);

                invoker.execute(new GrantPermissionCommand(remoteController, limitedAdmin.getId(),
                        AdminPermission.MANAGE_LOOKUPS.key()));
                check(remoteController.hasPermission(limitedAdmin.getId(), AdminPermission.MANAGE_LOOKUPS.key()),
                        "GrantPermissionCommand should persist over gRPC");

                invoker.undoLast();
                check(!remoteController.hasPermission(limitedAdmin.getId(), AdminPermission.MANAGE_LOOKUPS.key()),
                        "Undo GrantPermissionCommand should revoke over gRPC");
                auth.logout();
            } finally {
                AdminOperationsFactory.shutdownAll();
                System.clearProperty("foodbridge.remote.admin.host");
                System.clearProperty("foodbridge.remote.admin.port");
            }

            // 5. Server-down error handling
            server.stop();
            expects(IllegalStateException.class, () -> remoteProxy.isAdmin(superAdmin.getId()),
                    "Calling remote proxy after server shutdown should throw clear IllegalStateException");
        } finally {
            remoteProxy.close();
            server.stop();
        }

        System.out.println("PASS: " + assertions + " Remote Admin gRPC Proxy assertions.");
    }
}
