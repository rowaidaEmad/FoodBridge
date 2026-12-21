package foodbridge.controllers;

import java.util.List;

import foodbridge.models.enums.AdminPermission;
import foodbridge.models.lookups.Area;
import foodbridge.models.lookups.DonationStatus;
import foodbridge.models.lookups.EventType;
import foodbridge.models.lookups.FoodCategory;
import foodbridge.models.lookups.Unit;
import foodbridge.patterns.proxy.AccessGuard;
import foodbridge.patterns.proxy.remote.AdminOperationsFactory;
import foodbridge.repositories.AreaRepository;
import foodbridge.repositories.DonationStatusRepository;
import foodbridge.repositories.EventTypeRepository;
import foodbridge.repositories.FoodCategoryRepository;
import foodbridge.repositories.UnitRepository;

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
    private final AccessGuard guard;

    public LookupController(AuthController authController) {
        this.areaRepository = new AreaRepository();
        this.eventTypeRepository = new EventTypeRepository();
        this.donationStatusRepository = new DonationStatusRepository();
        this.foodCategoryRepository = new FoodCategoryRepository();
        this.unitRepository = new UnitRepository();
        this.guard = new AccessGuard(authController, AdminOperationsFactory.create());
    }

    //all add*, update*, delete* methods on Areas, DonationStatuses, EventTypes, FoodCategories, and Units
    // require active Admin with MANAGE_LOOKUPS.

    public void addArea(Area item) {
        guard.requireAdminPermission(AdminPermission.MANAGE_LOOKUPS);
        item.setCity(requireName(item.getCity()));
        item.setDistrict(requireName(item.getDistrict()));
        areaRepository.add(item);
    }

    public List<Area> listAreas() {
        guard.requireActiveUser();
        return areaRepository.findAll();
    }

    public void updateArea(Area item) {
        guard.requireAdminPermission(AdminPermission.MANAGE_LOOKUPS);
        item.setCity(requireName(item.getCity()));
        item.setDistrict(requireName(item.getDistrict()));
        areaRepository.update(item);
    }

    public void deleteArea(int id) {
        guard.requireAdminPermission(AdminPermission.MANAGE_LOOKUPS);
        areaRepository.delete(id);
    }

    public void addDonationStatus(DonationStatus item) {
        guard.requireAdminPermission(AdminPermission.MANAGE_LOOKUPS);
        item.setName(requireName(item.getName()));
        donationStatusRepository.add(item);
    }

    public List<DonationStatus> listDonationStatuss() {
        guard.requireActiveUser();
        return donationStatusRepository.findAll();
    }

    public void updateDonationStatus(DonationStatus item) {
        guard.requireAdminPermission(AdminPermission.MANAGE_LOOKUPS);
        item.setName(requireName(item.getName()));
        donationStatusRepository.update(item);
    }

    public void deleteDonationStatus(int id) {
        guard.requireAdminPermission(AdminPermission.MANAGE_LOOKUPS);
        donationStatusRepository.delete(id);
    }

    public void addEventType(EventType item) {
        guard.requireAdminPermission(AdminPermission.MANAGE_LOOKUPS);
        item.setName(requireName(item.getName()));
        eventTypeRepository.add(item);
    }

    public List<EventType> listEventTypes() {
        guard.requireActiveUser();
        return eventTypeRepository.findAll();
    }

    public void updateEventType(EventType item) {
        guard.requireAdminPermission(AdminPermission.MANAGE_LOOKUPS);
        item.setName(requireName(item.getName()));
        eventTypeRepository.update(item);
    }

    public void deleteEventType(int id) {
        guard.requireAdminPermission(AdminPermission.MANAGE_LOOKUPS);
        eventTypeRepository.delete(id);
    }

    public void addFoodCategory(FoodCategory item) {
        guard.requireAdminPermission(AdminPermission.MANAGE_LOOKUPS);
        item.setName(requireName(item.getName()));
        foodCategoryRepository.add(item);
    }

    public List<FoodCategory> listFoodCategorys() {
        guard.requireActiveUser();
        return foodCategoryRepository.findAll();
    }

    public void updateFoodCategory(FoodCategory item) {
        guard.requireAdminPermission(AdminPermission.MANAGE_LOOKUPS);
        item.setName(requireName(item.getName()));
        foodCategoryRepository.update(item);
    }

    public void deleteFoodCategory(int id) {
        guard.requireAdminPermission(AdminPermission.MANAGE_LOOKUPS);
        foodCategoryRepository.delete(id);
    }

    public void addUnit(Unit item) {
        guard.requireAdminPermission(AdminPermission.MANAGE_LOOKUPS);
        item.setName(requireName(item.getName()));
        unitRepository.add(item);
    }

    public List<Unit> listUnits() {
        guard.requireActiveUser();
        return unitRepository.findAll();
    }

    public void updateUnit(Unit item) {
        guard.requireAdminPermission(AdminPermission.MANAGE_LOOKUPS);
        item.setName(requireName(item.getName()));
        unitRepository.update(item);
    }

    public void deleteUnit(int id) {
        guard.requireAdminPermission(AdminPermission.MANAGE_LOOKUPS);
        unitRepository.delete(id);
    }

    private String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name is required");
        }
        return name.trim();
    }
}
