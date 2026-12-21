package foodbridge.controllers;

import java.util.List;

import foodbridge.models.enums.AdminPermission;
import foodbridge.models.users.Admin;
import foodbridge.models.users.User;
import foodbridge.patterns.proxy.AccessGuard;
import foodbridge.patterns.proxy.remote.AdminOperationsFactory;
import foodbridge.repositories.UserRepository;

/**
 * Profiles and (admin) user management.
 * Self-profile edits are allowed for the logged-in user; listing or managing other users
 * requires an active Admin with MANAGE_USERS.
 */
public class UserController {
    private final UserRepository userRepository;
    private final AccessGuard guard;

    public UserController(AuthController authController) {
        this.userRepository = new UserRepository();
        this.guard = new AccessGuard(authController, AdminOperationsFactory.create());
    }

    //added access control check to be the same user or admin with manageUsers permission
    public void updateContactInfo(int userId, String phone, String address) {
        guard.requireSelfOrAdminPermission(userId, AdminPermission.MANAGE_USERS);
        User user = requireUser(userId);
        user.updateContactInfo(phone, address);
        userRepository.update(user);
    }

    //added access control check to be the same user or admin with manageUsers permission
    public void changeEmail(int userId, String email) {
        guard.requireSelfOrAdminPermission(userId, AdminPermission.MANAGE_USERS);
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

    //added access control check to be the same user or admin with manageUsers permission
    public void setActive(int userId, boolean active) {
        Admin caller = guard.requireAdminPermission(AdminPermission.MANAGE_USERS);
        if (!active && caller.getId() == userId) {
            throw new IllegalArgumentException("You cannot deactivate your own account.");
        }
        User user = requireUser(userId);
        user.setActive(active);
        userRepository.update(user);
    }

    //added access control check to be the same user or admin with manageUsers permission
    public List<User> listUsers() {
        guard.requireAdminPermission(AdminPermission.MANAGE_USERS);
        return userRepository.findAll();
    }

    public User getUser(int userId) {
        guard.requireAdminPermission(AdminPermission.MANAGE_USERS);
        return requireUser(userId);
    }

    private User requireUser(int userId) {
        User user = userRepository.findById(userId);
        if (user == null) {
            throw new IllegalArgumentException("No user with id " + userId);
        }
        return user;
    }
}
