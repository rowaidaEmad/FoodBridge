package foodbridge.patterns.state;

import java.time.LocalDateTime;

import foodbridge.models.enums.PickupTaskStatus;
import foodbridge.models.operations.PickupTask;

public class PickedUpState implements PickupTaskState {
    @Override
    public void deliver(PickupTask task) {
        if (task.getBeneficiary() == null) {
            throw new IllegalStateException("This task has no beneficiary to deliver to.");
        }
        task.setDeliveryTime(LocalDateTime.now());
        task.setHoursSpent(task.calculateHours());
        task.setStatus(PickupTaskStatus.DELIVERED);
    }
}
