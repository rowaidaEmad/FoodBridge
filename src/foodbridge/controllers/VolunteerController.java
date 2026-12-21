package foodbridge.controllers;

import java.util.List;

import foodbridge.models.enums.AdminPermission;
import foodbridge.models.lookups.Area;
import foodbridge.models.operations.VolunteerHours;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.proxy.AccessGuard;
import foodbridge.patterns.proxy.remote.AdminOperationsFactory;
import foodbridge.repositories.AreaRepository;
import foodbridge.services.CertificateService;
import foodbridge.services.VolunteerMatchingService;
import foodbridge.services.VolunteerService;

/**
 * Volunteer profiles, hours, certificates and ranking.
 * Volunteers manage their own profile/hours/certificates; admin listing and ranking
 * require MANAGE_VOLUNTEERS (or MANAGE_EVENTS for event ranking).
 */
public class VolunteerController {
    private final VolunteerService volunteerService = new VolunteerService();
    private final CertificateService certificateService = new CertificateService();
    private final VolunteerMatchingService matchingService = new VolunteerMatchingService();
    private final AccessGuard guard;

    public VolunteerController(AuthController authController) {
        this.guard = new AccessGuard(authController, AdminOperationsFactory.create());
    }

    public Volunteer getVolunteer(int id) {
        guard.requireSelfVolunteerOrAdmin(id, AdminPermission.MANAGE_VOLUNTEERS);
        return volunteerService.getVolunteer(id);
    }

    public List<Volunteer> listVolunteers() {
        guard.requireAdminPermission(AdminPermission.MANAGE_VOLUNTEERS);
        return volunteerService.listVolunteers();
    }

    public void updateProfile(int id, String availability, boolean hasTransport, Integer areaId, List<String> skills,
            List<String> preferences) {
        guard.requireSelfVolunteerOrAdmin(id, AdminPermission.MANAGE_VOLUNTEERS);
        volunteerService.updateProfile(id, availability, hasTransport, areaId, skills, preferences);
    }

    public List<Area> listAreas() {
        guard.requireActiveUser();
        return new AreaRepository().findAll();
    }

    public void logHours(int volunteerId, double hours, String note) {
        guard.requireSelfVolunteerOrAdmin(volunteerId, AdminPermission.MANAGE_VOLUNTEERS);
        volunteerService.logHours(volunteerId, hours, note);
    }

    public List<VolunteerHours> viewHours(int volunteerId) {
        guard.requireSelfVolunteerOrAdmin(volunteerId, AdminPermission.MANAGE_VOLUNTEERS);
        return volunteerService.viewHours(volunteerId);
    }

    public String requestCertificate(int volunteerId) {
        guard.requireSelfVolunteerOrAdmin(volunteerId, AdminPermission.MANAGE_VOLUNTEERS);
        return certificateService.requestCertificate(volunteerId);
    }

    public List<String> strategyNames() {
        guard.requireActiveUser();
        return matchingService.strategyNames();
    }

    public List<Volunteer> rankForTask(int taskId, String strategyName) {
        guard.requireAdminPermission(AdminPermission.MANAGE_VOLUNTEERS);
        matchingService.setStrategy(strategyName);
        return matchingService.rankForTask(taskId);
    }

    public List<Volunteer> rankForEvent(int eventId, String strategyName) {
        guard.requireAdminPermission(AdminPermission.MANAGE_VOLUNTEERS, AdminPermission.MANAGE_EVENTS);
        matchingService.setStrategy(strategyName);
        return matchingService.rankForEvent(eventId);
    }
}
