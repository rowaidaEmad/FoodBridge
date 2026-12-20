package foodbridge.patterns.command;

import java.util.Objects;

import foodbridge.controllers.AdminController;

// Command pattern - ConcreteCommand
/**
 * Grants an AdminPermission to an admin account via AdminController (AdminServiceProxy)
 * and revokes it on undo().
 */
public class GrantPermissionCommand implements Command {
    private final AdminController adminController;
    private final int targetAdminId;
    private final String permission;

    public GrantPermissionCommand(AdminController adminController, int targetAdminId, String permission) {
        this.adminController = Objects.requireNonNull(adminController, "AdminController is required.");
        this.targetAdminId = targetAdminId;
        this.permission = Objects.requireNonNull(permission, "Permission is required.").trim();
    }

    @Override
    public void execute() {
        boolean added = adminController.addPermission(targetAdminId, permission);
        if (!added) {
            throw new IllegalStateException("Admin #" + targetAdminId + " already has permission " + permission + ".");
        }
    }

    @Override
    public void undo() {
        adminController.removePermission(targetAdminId, permission);
    }

    @Override
    public String getName() {
        return "GrantPermission";
    }

    @Override
    public String getDescription() {
        return "Granted " + permission + " to admin #" + targetAdminId;
    }
}
