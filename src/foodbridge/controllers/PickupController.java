package foodbridge.controllers;

import java.util.List;

import foodbridge.models.enums.AdminPermission;
import foodbridge.models.lookups.Area;
import foodbridge.models.operations.PickupTask;
import foodbridge.patterns.proxy.AccessGuard;
import foodbridge.patterns.proxy.remote.AdminOperationsFactory;
import foodbridge.repositories.AreaRepository;
import foodbridge.repositories.VolunteerRepository;
import foodbridge.patterns.proxy.AccessGuard;
import foodbridge.services.AdminService;
import foodbridge.services.PickupTaskService;

/**
 * Volunteer pickup tasks.
 * Volunteers manage their own tasks; admin task oversight and assignment require MANAGE_VOLUNTEERS.
 */
public class PickupController {
    private final PickupTaskService pickupTaskService = new PickupTaskService();
    private final AccessGuard guard;

    public PickupController(AuthController authController) {
        this.guard = new AccessGuard(authController, AdminOperationsFactory.create());
    }

    private final AccessGuard guard;

    public PickupController() {
        this(new AuthController());
    }

    public PickupController(AuthController auth) {
        guard = new AccessGuard(auth, new AdminService());
    }

    public List<PickupTask> listAll() {
        requireAdmin();
        return pickupTaskService.listAll();
    }

    public void cancelTask(int taskId, String reason) {
        requireAdmin();
        pickupTaskService.cancelTask(taskId, reason);
    }

    public void reassignTask(int taskId, int volunteerId) {
        requireAdmin();
        pickupTaskService.reassignTask(taskId, volunteerId);
    }

    private void requireAdmin() {
        guard.requireAdminPermission(AdminPermission.MANAGE_VOLUNTEERS);
    }

    public List<PickupTask> listTasks() {
        guard.requireAdminPermission(AdminPermission.MANAGE_VOLUNTEERS);
        return pickupTaskService.listPending();
    }

    /** areaId null = all areas. */
    public List<PickupTask> listAvailable(int volunteerId, Integer areaId) {
        guard.requireSelfVolunteerOrAdmin(volunteerId, AdminPermission.MANAGE_VOLUNTEERS);
        return pickupTaskService.viewAvailableTasks(volunteerId, areaId);
    }

    public List<Area> listAreas() {
        guard.requireActiveUser();
        return new AreaRepository().findAll();
    }

    public Area volunteerArea(int volunteerId) {
        guard.requireSelfVolunteerOrAdmin(volunteerId, AdminPermission.MANAGE_VOLUNTEERS);
        return new VolunteerRepository().findById(volunteerId).getArea();
    }

    public List<PickupTask> listMine(int volunteerId) {
        guard.requireSelfVolunteerOrAdmin(volunteerId, AdminPermission.MANAGE_VOLUNTEERS);
        return pickupTaskService.viewMyTasks(volunteerId);
    }

    public boolean acceptTask(int taskId, int volunteerId) {
        guard.requireSelfVolunteerOrAdmin(volunteerId, AdminPermission.MANAGE_VOLUNTEERS);
        return pickupTaskService.acceptTask(taskId, volunteerId);
    }

    public void declineTask(int taskId, int volunteerId) {
        guard.requireSelfVolunteerOrAdmin(volunteerId, AdminPermission.MANAGE_VOLUNTEERS);
        pickupTaskService.declineTask(taskId, volunteerId);
    }

    public void assignVolunteer(int taskId, int volunteerId) {
        guard.requireAdminPermission(AdminPermission.MANAGE_VOLUNTEERS);
        pickupTaskService.assignTask(taskId, volunteerId);
    }

    public void markPickedUp(int taskId, int volunteerId) {
        guard.requireSelfVolunteerOrAdmin(volunteerId, AdminPermission.MANAGE_VOLUNTEERS);
        pickupTaskService.markPickedUp(taskId, volunteerId);
    }

    public void markDelivered(int taskId, int volunteerId) {
        guard.requireSelfVolunteerOrAdmin(volunteerId, AdminPermission.MANAGE_VOLUNTEERS);
        pickupTaskService.markDelivered(taskId, volunteerId);
    }
}
