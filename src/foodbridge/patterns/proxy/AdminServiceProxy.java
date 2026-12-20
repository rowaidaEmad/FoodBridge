package foodbridge.patterns.proxy;

import java.util.Objects;
import java.util.Set;

import foodbridge.controllers.AuthController;
import foodbridge.models.enums.AdminPermission;
import foodbridge.models.users.Admin;
import foodbridge.models.users.User;
import foodbridge.services.AdminService;

// Proxy pattern - Protection Proxy
/*
  proxy: protection proxy for AdminOperations.
  enforces active session and MANAGE_PERMISSIONS checks before delegating to AdminService.
  admins may view their own permissions, but granting/revoking permissions or inspecting
  another admin requires MANAGE_PERMISSIONS.
 */

public class AdminServiceProxy implements AdminOperations {

    private final AdminService realService;
    private final AuthController auth;

    public AdminServiceProxy(AdminService realService, AuthController auth) {
        this.realService = Objects.requireNonNull(realService, "Real AdminService is required.");
        this.auth = Objects.requireNonNull(auth, "AuthController is required.");
    }

    @Override
    public boolean isAdmin(int adminId) {
        requireActiveUser();
        return realService.isAdmin(adminId);
    }

    @Override
    public Set<String> getPermissions(int adminId) {
        requireSelfOrManagePermissions(adminId);
        return realService.getPermissions(adminId);
    }

    @Override
    public boolean hasPermission(int adminId, String permission) {
        requireSelfOrManagePermissions(adminId);
        return realService.hasPermission(adminId, permission);
    }

    @Override
    public boolean addPermission(int adminId, String permission) {
        requireAdminPermission(AdminPermission.MANAGE_PERMISSIONS);
        return realService.addPermission(adminId, permission);
    }

    @Override
    public boolean removePermission(int adminId, String permission) {
        requireAdminPermission(AdminPermission.MANAGE_PERMISSIONS);
        return realService.removePermission(adminId, permission);
    }

    @Override
    public int getPermissionCount(int adminId) {
        requireSelfOrManagePermissions(adminId);
        return realService.getPermissionCount(adminId);
    }

    @Override
    public boolean hasAnyPermission(int adminId, Set<String> permissions) {
        requireSelfOrManagePermissions(adminId);
        return realService.hasAnyPermission(adminId, permissions);
    }

    @Override
    public void loadPermissions(Admin admin) {
        if (admin == null) {
            throw new IllegalArgumentException("Admin is required.");
        }
        requireSelfOrManagePermissions(admin.getId());
        realService.loadPermissions(admin);
    }

    private User requireActiveUser() {
        User current = auth.getCurrentUser();
        if (current == null || !current.isActive()) {
            throw new SecurityException("Please log in with an active account.");
        }
        return current;
    }

    private Admin requireActiveAdmin() {
        User current = requireActiveUser();
        if (!(current instanceof Admin admin) || !realService.isAdmin(admin.getId())) {
            throw new SecurityException("Access denied: admin privileges are required.");
        }
        return admin;
    }

    private Admin requireAdminPermission(AdminPermission permission) {
        Admin admin = requireActiveAdmin();
        if (!realService.hasPermission(admin.getId(), permission.key())) {
            throw new SecurityException("Access denied: missing required permission (" + permission.key() + ").");
        }
        return admin;
    }

    private void requireSelfOrManagePermissions(int targetAdminId) {
        Admin caller = requireActiveAdmin();
        if (caller.getId() == targetAdminId) {
            return;
        }
        if (!realService.hasPermission(caller.getId(), AdminPermission.MANAGE_PERMISSIONS.key())) {
            throw new SecurityException(
                    "Access denied: missing required permission (" + AdminPermission.MANAGE_PERMISSIONS.key() + ").");
        }
    }
}
