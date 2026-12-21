package foodbridge.patterns.state;

import foodbridge.models.enums.PickupTaskStatus;
import foodbridge.models.operations.PickupTask;
import foodbridge.models.users.Volunteer;

public class PendingState implements PickupTaskState {
    @Override
    public boolean canAssign() {
        return true;
    }

    @Override
    public void assign(PickupTask task, Volunteer volunteer) {
        task.setVolunteer(volunteer);
        task.setStatus(PickupTaskStatus.ASSIGNED);
    }

    @Override
    public void cancel(PickupTask task) {
        task.setStatus(PickupTaskStatus.CANCELLED);
    }
}
