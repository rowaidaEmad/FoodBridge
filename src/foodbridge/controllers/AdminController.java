package foodbridge.controllers;

import java.util.Set;

import foodbridge.patterns.proxy.AdminOperations;
import foodbridge.patterns.proxy.AdminServiceProxy;
import foodbridge.patterns.proxy.remote.AdminOperationsFactory;


public class AdminController {
    private final AdminOperations service;

    public AdminController(AuthController authController) {
        this.service = new AdminServiceProxy(AdminOperationsFactory.create(), authController);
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
