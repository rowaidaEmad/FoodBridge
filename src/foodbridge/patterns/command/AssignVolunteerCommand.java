package foodbridge.patterns.command;

import java.util.Objects;

import foodbridge.controllers.PickupController;

// Command pattern - ConcreteCommand
/**
 * Assigns a volunteer to a pending pickup task via PickupController, and unassigns
 * (releases) the task back to PENDING on undo().
 */
public class AssignVolunteerCommand implements Command {
    private final PickupController pickupController;
    private final int taskId;
    private final int volunteerId;

    public AssignVolunteerCommand(PickupController pickupController, int taskId, int volunteerId) {
        this.pickupController = Objects.requireNonNull(pickupController, "PickupController is required.");
        this.taskId = taskId;
        this.volunteerId = volunteerId;
    }

    @Override
    public void execute() {
        pickupController.assignVolunteer(taskId, volunteerId);
    }

    @Override
    public void undo() {
        pickupController.declineTask(taskId, volunteerId);
    }

    @Override
    public String getName() {
        return "AssignVolunteer";
    }

    @Override
    public String getDescription() {
        return "Assigned volunteer #" + volunteerId + " to pickup task #" + taskId;
    }
}
