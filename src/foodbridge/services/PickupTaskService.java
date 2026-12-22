package foodbridge.services;

import java.util.List;

import foodbridge.models.enums.PickupTaskStatus;
import foodbridge.models.operations.PickupTask;
import foodbridge.models.users.Volunteer;
import foodbridge.repositories.PickupTaskRepository;
import foodbridge.repositories.VolunteerRepository;

/**
 * Accepting, assigning and completing pickup tasks.
 */
public class PickupTaskService {
    private final PickupTaskRepository pickupTaskRepository = new PickupTaskRepository();
    private final VolunteerRepository volunteerRepository = new VolunteerRepository();
    private final CommunicationService communicationService = new CommunicationService();

    public List<PickupTask> listPending() {
        return pickupTaskRepository.findAvailable();
    }

    /** Pending tasks the volunteer qualifies for; areaId filters by area, null shows every area. */
    public List<PickupTask> viewAvailableTasks(int volunteerId, Integer areaId) {
        Volunteer volunteer = requireVolunteer(volunteerId);
        List<PickupTask> pending = areaId == null
                ? pickupTaskRepository.findAvailable()
                : pickupTaskRepository.findAvailableInArea(areaId);
        return pending.stream()
                .filter(task -> isQualified(volunteer, task))
                .toList();
    }

    public List<PickupTask> viewMyTasks(int volunteerId) {
        return pickupTaskRepository.findByVolunteer(volunteerId);
    }

    /** Returns false if the task was already taken. */
    public boolean acceptTask(int taskId, int volunteerId) {
        PickupTask task = requireTask(taskId);
        Volunteer volunteer = requireVolunteer(volunteerId);
        requireQualified(volunteer, task);
        if (!task.canBeAssigned()) {
            return false;
        }
        task.assign(volunteer);
        return pickupTaskRepository.claim(taskId, volunteerId);
    }

    public void declineTask(int taskId, int volunteerId) {
        requireOwnTask(taskId, volunteerId).decline();
        if (!pickupTaskRepository.release(taskId, volunteerId)) {
            throw new IllegalStateException("Only a task assigned to you and not yet picked up can be declined.");
        }
    }

    public void markPickedUp(int taskId, int volunteerId) {
        PickupTask task = requireOwnTask(taskId, volunteerId);
        task.markPickedUp();
        pickupTaskRepository.savePickedUp(task);
    }

    public void markDelivered(int taskId, int volunteerId) {
        PickupTask task = requireOwnTask(taskId, volunteerId);
        task.markDelivered();
        pickupTaskRepository.completeDelivery(task);
        if (task.getBeneficiary() != null) {
            try {
                communicationService.notifyUser(task.getBeneficiary().getId(),
                        "Delivery completed",
                        "Food from donation #" + task.getDonation().getId()
                                + " was delivered to you (pickup task #" + taskId + ").",
                        "IN_APP");
            } catch (RuntimeException e) {
                System.out.println("[PICKUP] Delivery saved, but the beneficiary could not be notified: "
                        + e.getMessage());
            }
        }
    }

    public void assignTask(int taskId, int volunteerId) {
        PickupTask task = requireTask(taskId);
        requireQualified(requireVolunteer(volunteerId), task);
        if (!pickupTaskRepository.claim(taskId, volunteerId)) {
            throw new IllegalStateException("This task is already taken.");
        }
        notifyVolunteer(volunteerId, "You were assigned pickup task #" + taskId + ".");
    }

    public List<PickupTask> listAll() {
        return pickupTaskRepository.findAll();
    }

    public void reassignTask(int taskId, int newVolunteerId) {
        PickupTask task = requireTask(taskId);
        Volunteer volunteer = requireVolunteer(newVolunteerId);
        requireQualified(volunteer, task);
        Volunteer previous = task.getVolunteer();
        task.decline();
        task.assign(volunteer);
        if (!pickupTaskRepository.reassign(taskId, newVolunteerId)) {
            throw new IllegalStateException("This task was already updated. Refresh and try again.");
        }
        notifyVolunteer(previous.getId(), "Pickup task #" + taskId + " was given to another volunteer.");
        notifyVolunteer(newVolunteerId, "You were assigned pickup task #" + taskId + ".");
    }

    public void cancelTask(int taskId, String reason) {
        cancel(requireTask(taskId), reason);
    }

    /** False if the donation has no open task; throws if the food was already picked up. */
    public boolean cancelTaskForDonation(int foodDonationId, String reason) {
        PickupTask task = pickupTaskRepository.findByDonation(foodDonationId);
        if (task == null || task.getStatus() == PickupTaskStatus.CANCELLED) {
            return false;
        }
        cancel(task, reason);
        return true;
    }

    private void cancel(PickupTask task, String reason) {
        task.cancel();
        if (!pickupTaskRepository.cancel(task.getId())) {
            throw new IllegalStateException("This task was already updated. Refresh and try again.");
        }
        if (task.getVolunteer() != null) {
            notifyVolunteer(task.getVolunteer().getId(),
                    "Pickup task #" + task.getId() + " was cancelled: " + reason);
        }
    }

    private void notifyVolunteer(int volunteerId, String message) {
        communicationService.notifyUser(volunteerId, "Pickup task", message, "IN_APP");
    }

    private boolean isQualified(Volunteer volunteer, PickupTask task) {
        String skill = task.getRequiredSkill();
        return volunteer.hasTransport() && (skill == null || volunteer.hasSkill(skill));
    }

    private void requireQualified(Volunteer volunteer, PickupTask task) {
        if (!isQualified(volunteer, task)) {
            throw new IllegalArgumentException(volunteer.getName() + " does not meet this task's requirements.");
        }
    }

    private PickupTask requireTask(int taskId) {
        PickupTask task = pickupTaskRepository.findById(taskId);
        if (task == null) {
            throw new IllegalArgumentException("No task with id " + taskId);
        }
        return task;
    }

    private PickupTask requireOwnTask(int taskId, int volunteerId) {
        PickupTask task = requireTask(taskId);
        if (task.getVolunteer() == null || task.getVolunteer().getId() != volunteerId) {
            throw new IllegalArgumentException("This task is not assigned to you.");
        }
        return task;
    }

    private Volunteer requireVolunteer(int volunteerId) {
        Volunteer volunteer = volunteerRepository.findById(volunteerId);
        if (volunteer == null) {
            throw new IllegalArgumentException("No volunteer with id " + volunteerId);
        }
        return volunteer;
    }
}
