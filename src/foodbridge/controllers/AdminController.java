package foodbridge.controllers;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import foodbridge.models.enums.AdminPermission;
import foodbridge.models.users.Admin;
import foodbridge.models.users.User;
import foodbridge.patterns.proxy.AdminOperations;
import foodbridge.patterns.proxy.AdminServiceProxy;
import foodbridge.patterns.proxy.remote.AdminOperationsFactory;
import foodbridge.repositories.UserRepository;


public class AdminController {
    private final AdminOperations service;
    private final AuthController authController;
    private final UserRepository userRepository;

    public AdminController(AuthController authController) {
        this.authController = Objects.requireNonNull(authController, "AuthController is required.");
        this.service = new AdminServiceProxy(AdminOperationsFactory.create(), authController);
        this.userRepository = new UserRepository();
    }

    /**
     * Returns all admins when the logged-in admin holds MANAGE_PERMISSIONS;
     * otherwise returns only the logged-in admin so limited admins can still view their own permissions.
     */
    public List<Admin> listAdmins() {
        User current = authController.getCurrentUser();
        if (!(current instanceof Admin admin) || !current.isActive()) {
            throw new SecurityException("Access denied: active admin session is required.");
        }
        if (!service.hasPermission(admin.getId(), AdminPermission.MANAGE_PERMISSIONS.key())) {
            return List.of(admin);
        }
        return userRepository.findAll().stream()
                .filter(u -> u instanceof Admin)
                .map(u -> (Admin) u)
                .sorted(Comparator.comparingInt(Admin::getId))
                .toList();
    }

    public boolean isAdmin(int adminId) {
        return service.isAdmin(adminId);
    }

    public Set<String> getPermissions(int adminId) {
        return service.getPermissions(adminId);
    }

    public boolean hasPermission(int adminId, String permission) {
        return service.hasPermission(adminId, permission);
    }

    public boolean addPermission(int adminId, String permission) {
        return service.addPermission(adminId, permission);
    }

    public boolean removePermission(int adminId, String permission) {
        return service.removePermission(adminId, permission);
    }

    public int getPermissionCount(int adminId) {
        return service.getPermissionCount(adminId);
    }

    public boolean hasAnyPermission(int adminId, Set<String> permissions) {
        return service.hasAnyPermission(adminId, permissions);
    }
}
