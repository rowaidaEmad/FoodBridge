package foodbridge.patterns.proxy;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import foodbridge.controllers.AuthController;
import foodbridge.models.enums.AdminPermission;
import foodbridge.models.users.Admin;
import foodbridge.models.users.Beneficiary;
import foodbridge.models.users.User;
import foodbridge.models.users.Volunteer;

/*
 shared session and permission enforcement helper reused by Protection Proxies
 and Admin controllers so authorization checks live in one place.
 */
public class AccessGuard {
    private final AuthController auth;
    private final AdminOperations adminService;

    public AccessGuard(AuthController auth, AdminOperations adminService) {
        this.auth = Objects.requireNonNull(auth, "AuthController is required.");
        this.adminService = Objects.requireNonNull(adminService, "AdminOperations is required.");
    }

    public User requireActiveUser() {
        User current = auth.getCurrentUser();
        if (current == null || !current.isActive()) {
            throw new SecurityException("Please log in with an active account.");
        }
        return current;
    }

    public Admin requireActiveAdmin() {
        User current = requireActiveUser();
        if (!(current instanceof Admin admin) || !adminService.isAdmin(admin.getId())) {
            throw new SecurityException("Access denied: admin privileges are required.");
        }
        return admin;
    }

    public Admin requireAdminPermission(AdminPermission... required) {
        Admin admin = requireActiveAdmin();
        if (required.length == 0) {
            return admin;
        }
        Set<String> keys = new LinkedHashSet<>();
        for (AdminPermission permission : required) {
            keys.add(permission.key());
        }
        if (!adminService.hasAnyPermission(admin.getId(), keys)) {
            throw new SecurityException(
                    "Access denied: missing required permission (" + String.join(" or ", keys) + ").");
        }
        return admin;
    }

    public void requireSelfOrAdminPermission(int targetUserId, AdminPermission... adminPermissions) {
        User current = requireActiveUser();
        if (current.getId() == targetUserId) {
            return;
        }
        requireAdminPermission(adminPermissions);
    }

    public void requireSelfAdminOrPermission(int targetAdminId, AdminPermission... adminPermissions) {
        Admin caller = requireActiveAdmin();
        if (caller.getId() == targetAdminId) {
            return;
        }
        requireAdminPermission(adminPermissions);
    }

    public void requireSelfVolunteerOrAdmin(int volunteerId, AdminPermission... adminPermissions) {
        User current = requireActiveUser();
        if (current instanceof Volunteer && current.getId() == volunteerId) {
            return;
        }
        if (current instanceof Admin) {
            requireAdminPermission(adminPermissions);
            return;
        }
        throw new SecurityException("Access denied: you can only manage your own volunteer records.");
    }

    public Beneficiary requireActiveBeneficiary() {
        User current = requireActiveUser();
        if (!(current instanceof Beneficiary beneficiary)) {
            throw new SecurityException("Access denied: beneficiary account required.");
        }
        return beneficiary;
    }

    public void requireSelfBeneficiaryOrAdmin(int beneficiaryId, AdminPermission... adminPermissions) {
        User current = requireActiveUser();
        if (current instanceof Beneficiary && current.getId() == beneficiaryId) {
            return;
        }
        if (current instanceof Admin) {
            requireAdminPermission(adminPermissions);
            return;
        }
        throw new SecurityException("Access denied: you can only access your own beneficiary records.");
    }

    public void requireBeneficiaryOrAdminPermission(AdminPermission... adminPermissions) {
        User current = requireActiveUser();
        if (current instanceof Beneficiary) {
            return;
        }
        if (current instanceof Admin) {
            requireAdminPermission(adminPermissions);
            return;
        }
        throw new SecurityException("Access is restricted to beneficiaries and authorized admins.");
    }
}
