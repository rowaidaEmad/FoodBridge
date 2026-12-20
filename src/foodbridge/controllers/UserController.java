package foodbridge.controllers;

import java.util.List;
import java.util.Objects;

import foodbridge.models.enums.AdminPermission;
import foodbridge.models.users.Admin;
import foodbridge.models.users.User;
import foodbridge.repositories.UserRepository;
import foodbridge.services.AdminService;

/**
 * Profiles and (admin) user management.
 * Self-profile edits are allowed for the logged-in user; listing or managing other users
 * requires an active Admin with MANAGE_USERS.
 */
public class UserController {
    private final UserRepository userRepository;
    private final AuthController auth;
    private final AdminService adminService;

    public UserController(AuthController authController) {
        this.userRepository = new UserRepository();
        this.auth = Objects.requireNonNull(authController, "AuthController is required.");
        this.adminService = new AdminService();
    }

    public void updateContactInfo(int userId, String phone, String address) {
        requireSelfOrManageUsers(userId);
        User user = requireUser(userId);
        user.updateContactInfo(phone, address);
        userRepository.update(user);
    }

    public void changeEmail(int userId, String email) {
        requireSelfOrManageUsers(userId);
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Enter an email address.");
        }
        User sameEmail = userRepository.findByEmail(email.trim());
        if (sameEmail != null && sameEmail.getId() != userId) {
            throw new IllegalArgumentException("Another account already uses this email.");
        }
        User user = requireUser(userId);
        user.changeEmail(email.trim());
        userRepository.update(user);
    }

    public void setActive(int userId, boolean active) {
        Admin caller = requireManageUsers();
        if (!active && caller.getId() == userId) {
            throw new IllegalArgumentException("You cannot deactivate your own account.");
        }
        User user = requireUser(userId);
        user.setActive(active);
        userRepository.update(user);
    }

    public List<User> listUsers() {
        requireManageUsers();
        return userRepository.findAll();
    }

    private User requireActiveUser() {
        User current = auth.getCurrentUser();
        if (current == null || !current.isActive()) {
            throw new SecurityException("Please log in with an active account.");
        }
        return current;
    }

    private Admin requireManageUsers() {
        User current = requireActiveUser();
        if (!(current instanceof Admin admin) || !adminService.isAdmin(admin.getId())) {
            throw new SecurityException("Access denied: admin privileges are required.");
        }
        if (!adminService.hasPermission(admin.getId(), AdminPermission.MANAGE_USERS.key())) {
            throw new SecurityException(
                    "Access denied: missing required permission (" + AdminPermission.MANAGE_USERS.key() + ").");
        }
        return admin;
    }

    private void requireSelfOrManageUsers(int targetUserId) {
        User current = requireActiveUser();
        if (current.getId() == targetUserId) {
            return;
        }
        requireManageUsers();
    }

    private User requireUser(int userId) {
        User user = userRepository.findById(userId);
        if (user == null) {
            throw new IllegalArgumentException("No user with id " + userId);
        }
        return user;
    }
}
