package foodbridge.patterns.command;

import java.util.Objects;

import foodbridge.controllers.PickupController;

// Command pattern - ConcreteCommand
/**
 * Unassigns (releases) a volunteer from an assigned pickup task via PickupController,
 * and re-assigns them on undo().
 */
public class UnassignVolunteerCommand implements Command {
    private final PickupController pickupController;
    private final int taskId;
    private final int volunteerId;

    public UnassignVolunteerCommand(PickupController pickupController, int taskId, int volunteerId) {
        this.pickupController = Objects.requireNonNull(pickupController, "PickupController is required.");
        this.taskId = taskId;
        this.volunteerId = volunteerId;
    }

    @Override
    public void execute() {
        pickupController.declineTask(taskId, volunteerId);
    }

    @Override
    public void undo() {
        pickupController.assignVolunteer(taskId, volunteerId);
    }

    @Override
    public String getName() {
        return "UnassignVolunteer";
    }

    @Override
    public String getDescription() {
        return "Unassigned volunteer #" + volunteerId + " from pickup task #" + taskId;
    }
}
