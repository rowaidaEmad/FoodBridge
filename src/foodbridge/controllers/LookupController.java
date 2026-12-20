package foodbridge.controllers;

import java.util.List;
import java.util.Objects;

import foodbridge.models.enums.AdminPermission;
import foodbridge.models.lookups.Area;
import foodbridge.models.lookups.DonationStatus;
import foodbridge.models.lookups.EventType;
import foodbridge.models.lookups.FoodCategory;
import foodbridge.models.lookups.Unit;
import foodbridge.models.users.Admin;
import foodbridge.models.users.User;
import foodbridge.repositories.AreaRepository;
import foodbridge.repositories.DonationStatusRepository;
import foodbridge.repositories.EventTypeRepository;
import foodbridge.repositories.FoodCategoryRepository;
import foodbridge.repositories.UnitRepository;
import foodbridge.services.AdminService;

/**
 * Admin CRUD on the 5 lookup tables.
 * Read operations require an active logged-in user; add/update/delete require
 * an active Admin with MANAGE_LOOKUPS.
 */
public class LookupController {
    private final AreaRepository areaRepository;
    private final DonationStatusRepository donationStatusRepository;
    private final EventTypeRepository eventTypeRepository;
    private final FoodCategoryRepository foodCategoryRepository;
    private final UnitRepository unitRepository;
    private final AuthController auth;
    private final AdminService adminService;

    public LookupController(AuthController authController) {
        this.areaRepository = new AreaRepository();
        this.eventTypeRepository = new EventTypeRepository();
        this.donationStatusRepository = new DonationStatusRepository();
        this.foodCategoryRepository = new FoodCategoryRepository();
        this.unitRepository = new UnitRepository();
        this.auth = Objects.requireNonNull(authController, "AuthController is required.");
        this.adminService = new AdminService();
    }

    public void addArea(Area item) {
        requireManageLookups();
        item.setCity(requireName(item.getCity()));
        item.setDistrict(requireName(item.getDistrict()));
        areaRepository.add(item);
    }

    public List<Area> listAreas() {
        requireActiveUser();
        return areaRepository.findAll();
    }

    public void updateArea(Area item) {
        requireManageLookups();
        item.setCity(requireName(item.getCity()));
        item.setDistrict(requireName(item.getDistrict()));
        areaRepository.update(item);
    }

    public void deleteArea(int id) {
        requireManageLookups();
        areaRepository.delete(id);
    }

    public void addDonationStatus(DonationStatus item) {
        requireManageLookups();
        item.setName(requireName(item.getName()));
        donationStatusRepository.add(item);
    }

    public List<DonationStatus> listDonationStatuss() {
        requireActiveUser();
        return donationStatusRepository.findAll();
    }

    public void updateDonationStatus(DonationStatus item) {
        requireManageLookups();
        item.setName(requireName(item.getName()));
        donationStatusRepository.update(item);
    }

    public void deleteDonationStatus(int id) {
        requireManageLookups();
        donationStatusRepository.delete(id);
    }

    public void addEventType(EventType item) {
        requireManageLookups();
        item.setName(requireName(item.getName()));
        eventTypeRepository.add(item);
    }

    public List<EventType> listEventTypes() {
        requireActiveUser();
        return eventTypeRepository.findAll();
    }

    public void updateEventType(EventType item) {
        requireManageLookups();
        item.setName(requireName(item.getName()));
        eventTypeRepository.update(item);
    }

    public void deleteEventType(int id) {
        requireManageLookups();
        eventTypeRepository.delete(id);
    }

    public void addFoodCategory(FoodCategory item) {
        requireManageLookups();
        item.setName(requireName(item.getName()));
        foodCategoryRepository.add(item);
    }

    public List<FoodCategory> listFoodCategorys() {
        requireActiveUser();
        return foodCategoryRepository.findAll();
    }

    public void updateFoodCategory(FoodCategory item) {
        requireManageLookups();
        item.setName(requireName(item.getName()));
        foodCategoryRepository.update(item);
    }

    public void deleteFoodCategory(int id) {
        requireManageLookups();
        foodCategoryRepository.delete(id);
    }

    public void addUnit(Unit item) {
        requireManageLookups();
        item.setName(requireName(item.getName()));
        unitRepository.add(item);
    }

    public List<Unit> listUnits() {
        requireActiveUser();
        return unitRepository.findAll();
    }

    public void updateUnit(Unit item) {
        requireManageLookups();
        item.setName(requireName(item.getName()));
        unitRepository.update(item);
    }

    public void deleteUnit(int id) {
        requireManageLookups();
        unitRepository.delete(id);
    }

    private User requireActiveUser() {
        User current = auth.getCurrentUser();
        if (current == null || !current.isActive()) {
            throw new SecurityException("Please log in with an active account.");
        }
        return current;
    }

    private void requireManageLookups() {
        User current = requireActiveUser();
        if (!(current instanceof Admin admin) || !adminService.isAdmin(admin.getId())) {
            throw new SecurityException("Access denied: admin privileges are required.");
        }
        if (!adminService.hasPermission(admin.getId(), AdminPermission.MANAGE_LOOKUPS.key())) {
            throw new SecurityException(
                    "Access denied: missing required permission (" + AdminPermission.MANAGE_LOOKUPS.key() + ").");
        }
    }

    private String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name is required");
        }
        return name.trim();
    }
}
