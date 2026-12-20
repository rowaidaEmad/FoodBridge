package foodbridge.patterns.command;

import java.util.Objects;

import foodbridge.controllers.UserController;
import foodbridge.models.users.User;

// command pattern, concreteCommand
/**
 * Activates or deactivates a user account via AccessGuard-protected UserController,
 * capturing the previous active state so undo() restores it exactly.
 */
public class ToggleUserActiveCommand implements Command {
    private final UserController userController;
    private final int userId;
    private final boolean targetActive;
    private Boolean previousActive;
    private String userEmail;

    public ToggleUserActiveCommand(UserController userController, int userId, boolean targetActive) {
        this.userController = Objects.requireNonNull(userController, "UserController is required.");
        this.userId = userId;
        this.targetActive = targetActive;
    }

    @Override
    public void execute() {
        User current = userController.getUser(userId);
        if (current.isActive() == targetActive) {
            throw new IllegalStateException("User #" + userId + " is already " + (targetActive ? "active." : "inactive."));
        }
        this.previousActive = current.isActive();
        this.userEmail = current.getEmail();
        userController.setActive(userId, targetActive);
    }

    @Override
    public void undo() {
        if (previousActive == null) {
            throw new IllegalStateException("Cannot undo user status toggle before it has executed.");
        }
        userController.setActive(userId, previousActive);
    }

    @Override
    public String getName() {
        return "ToggleUserActive";
    }

    @Override
    public String getDescription() {
        String verb = targetActive ? "Activated" : "Deactivated";
        String who = (userEmail == null || userEmail.isBlank()) ? "user #" + userId : userEmail + " (#" + userId + ")";
        return verb + " " + who;
    }
}
