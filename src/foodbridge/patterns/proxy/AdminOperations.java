package foodbridge.patterns.proxy;

import java.util.Set;

import foodbridge.models.users.Admin;

// Proxy pattern - Subject

/*
  proxy:  subject interface for admin permission operations.
  implemented by AdminService the real service and AdminServiceProxy the protection.

*/

public interface AdminOperations {
    boolean isAdmin(int adminId);

    Set<String> getPermissions(int adminId);

    boolean hasPermission(int adminId, String permission);

    boolean addPermission(int adminId, String permission);

    boolean removePermission(int adminId, String permission);

    int getPermissionCount(int adminId);

    boolean hasAnyPermission(int adminId, Set<String> permissions);

    void loadPermissions(Admin admin);
}
