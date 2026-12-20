package foodbridge.patterns.command;

import java.util.Objects;

import foodbridge.controllers.AdminController;

// Command pattern - ConcreteCommand
/**
 * Revokes an AdminPermission from an admin account via AdminController (AdminServiceProxy)
 * and re-grants it on undo().
 */
public class RevokePermissionCommand implements Command {
    private final AdminController adminController;
    private final int targetAdminId;
    private final String permission;

    public RevokePermissionCommand(AdminController adminController, int targetAdminId, String permission) {
        this.adminController = Objects.requireNonNull(adminController, "AdminController is required.");
        this.targetAdminId = targetAdminId;
        this.permission = Objects.requireNonNull(permission, "Permission is required.").trim();
    }

    @Override
    public void execute() {
        boolean removed = adminController.removePermission(targetAdminId, permission);
        if (!removed) {
            throw new IllegalStateException("Admin #" + targetAdminId + " does not have permission " + permission + ".");
        }
    }

    @Override
    public void undo() {
        adminController.addPermission(targetAdminId, permission);
    }

    @Override
    public String getName() {
        return "RevokePermission";
    }

    @Override
    public String getDescription() {
        return "Revoked " + permission + " from admin #" + targetAdminId;
    }
}
