package foodbridge.patterns.proxy;

import java.util.Objects;
import java.util.Set;

import foodbridge.controllers.AuthController;
import foodbridge.models.enums.AdminPermission;
import foodbridge.models.users.Admin;

// Proxy pattern - Protection Proxy
/*
  proxy: protection proxy for AdminOperations.
  enforces active session and MANAGE_PERMISSIONS checks via AccessGuard before delegating
  to any AdminOperations target (local AdminService or RemoteAdminServiceProxy).
  admins may view their own permissions, but granting/revoking permissions or inspecting
  another admin requires MANAGE_PERMISSIONS.
 */

public class AdminServiceProxy implements AdminOperations {

    private final AdminOperations realService;
    private final AccessGuard guard;

    public AdminServiceProxy(AdminOperations realService, AuthController auth) {
        this.realService = Objects.requireNonNull(realService, "Target AdminOperations is required.");
        this.guard = new AccessGuard(auth, realService);
    }

    @Override
    public boolean isAdmin(int adminId) {
        guard.requireActiveUser();
        return realService.isAdmin(adminId);
    }

    @Override
    public Set<String> getPermissions(int adminId) {
        guard.requireSelfAdminOrPermission(adminId, AdminPermission.MANAGE_PERMISSIONS);
        return realService.getPermissions(adminId);
    }

    @Override
    public boolean hasPermission(int adminId, String permission) {
        guard.requireSelfAdminOrPermission(adminId, AdminPermission.MANAGE_PERMISSIONS);
        return realService.hasPermission(adminId, permission);
    }

    @Override
    public boolean addPermission(int adminId, String permission) {
        guard.requireAdminPermission(AdminPermission.MANAGE_PERMISSIONS);
        return realService.addPermission(adminId, permission);
    }

    @Override
    public boolean removePermission(int adminId, String permission) {
        guard.requireAdminPermission(AdminPermission.MANAGE_PERMISSIONS);
        return realService.removePermission(adminId, permission);
    }

    @Override
    public int getPermissionCount(int adminId) {
        guard.requireSelfAdminOrPermission(adminId, AdminPermission.MANAGE_PERMISSIONS);
        return realService.getPermissionCount(adminId);
    }

    @Override
    public boolean hasAnyPermission(int adminId, Set<String> permissions) {
        guard.requireSelfAdminOrPermission(adminId, AdminPermission.MANAGE_PERMISSIONS);
        return realService.hasAnyPermission(adminId, permissions);
    }

    @Override
    public void loadPermissions(Admin admin) {
        if (admin == null) {
            throw new IllegalArgumentException("Admin is required.");
        }
        guard.requireSelfAdminOrPermission(admin.getId(), AdminPermission.MANAGE_PERMISSIONS);
        realService.loadPermissions(admin);
    }
}
