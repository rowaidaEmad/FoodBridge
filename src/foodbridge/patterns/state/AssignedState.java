package foodbridge.patterns.state;

import java.time.LocalDateTime;

import foodbridge.models.enums.PickupTaskStatus;
import foodbridge.models.operations.PickupTask;

public class AssignedState implements PickupTaskState {
    @Override
    public void decline(PickupTask task) {
        task.setVolunteer(null);
        task.setStatus(PickupTaskStatus.PENDING);
    }

    @Override
    public void pickUp(PickupTask task) {
        task.setPickupTime(LocalDateTime.now());
        task.setStatus(PickupTaskStatus.PICKED_UP);
    }

    @Override
    public void cancel(PickupTask task) {
        task.setStatus(PickupTaskStatus.CANCELLED);
    }
}
