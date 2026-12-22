package foodbridge.patterns.state;

import foodbridge.models.enums.PickupTaskStatus;
import foodbridge.models.operations.PickupTask;
import foodbridge.models.users.Volunteer;

// State pattern: each state overrides only the moves it allows.
public interface PickupTaskState {

    static PickupTaskState of(PickupTaskStatus status) {
        return switch (status) {
            case PENDING -> new PendingState();
            case ASSIGNED -> new AssignedState();
            case PICKED_UP -> new PickedUpState();
            case DELIVERED -> new DeliveredState();
            case CANCELLED -> new CancelledState();
        };
    }

    default boolean canAssign() {
        return false;
    }

    default void assign(PickupTask task, Volunteer volunteer) {
        throw new IllegalStateException("Only a pending task can be assigned.");
    }

    default void decline(PickupTask task) {
        throw new IllegalStateException("Only an assigned task that is not picked up can be declined.");
    }

    default void pickUp(PickupTask task) {
        throw new IllegalStateException("Only an assigned task can be picked up.");
    }

    default void deliver(PickupTask task) {
        throw new IllegalStateException("Only a picked up task can be delivered.");
    }

    default void cancel(PickupTask task) {
        throw new IllegalStateException("Only a pending or assigned task can be cancelled.");
    }
}
