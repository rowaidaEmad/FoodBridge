package foodbridge.controllers;

import java.util.List;

import foodbridge.models.donations.Donation;
import foodbridge.models.donations.DonationDetails;
import foodbridge.models.donations.DonationProcessingResult;
import foodbridge.models.donations.PaymentInput;
import foodbridge.models.donations.Receipt;
import foodbridge.models.enums.AdminPermission;
import foodbridge.models.lookups.Area;
import foodbridge.models.lookups.DonationStatus;
import foodbridge.models.lookups.FoodCategory;
import foodbridge.models.lookups.Unit;
import foodbridge.patterns.decorator.ReceiptOptions;
import foodbridge.patterns.facade.DonationWorkflowFacade;
import foodbridge.patterns.facade.DonationWorkflowResult;
import foodbridge.patterns.proxy.AccessGuard;
import foodbridge.patterns.proxy.remote.AdminOperationsFactory;
import foodbridge.repositories.AreaRepository;
import foodbridge.repositories.DonationRepository;
import foodbridge.repositories.DonationStatusRepository;
import foodbridge.repositories.FoodCategoryRepository;
import foodbridge.repositories.UnitRepository;
import foodbridge.services.DonationService;
import foodbridge.services.ReceiptService;

/**
 * Donations, payments and receipts.
 */
public class DonationController {
    private DonationService donationService;
    private ReceiptService receiptService;
    private DonationRepository donationRepository;
    private FoodCategoryRepository foodCategoryRepository;
    private UnitRepository unitRepository;
    private final DonationStatusRepository donationStatusRepository;
    private final DonationWorkflowFacade facade;
    /** Null for the no-argument constructor (donor screens); the admin methods then refuse to run. */
    private final AccessGuard guard;

    /** Donor use and tests. The admin methods (listAllDonations, ...) need the AuthController constructor. */
    public DonationController() {
        this((AccessGuard) null);
    }

    /** Admin screens: the admin methods check the live login session and MANAGE_DONATIONS. */
    public DonationController(AuthController auth) {
        this(new AccessGuard(auth, AdminOperationsFactory.create()));
    }

    private DonationController(AccessGuard guard) {
        this.guard = guard;
        donationRepository = new DonationRepository();
        donationStatusRepository = new DonationStatusRepository();
        donationService = new DonationService(donationRepository);
        foodCategoryRepository = new FoodCategoryRepository();
        unitRepository = new UnitRepository();
        receiptService = new ReceiptService();
        facade = new DonationWorkflowFacade();
    }

    /** type is "money" or "food"; DonationService picks the matching DonationFactory. */
    public int createDonation(String type, DonationDetails request) {
        return donationService.createDonation(type, request);
    }

    public List<Area> listAreas() {
        return new AreaRepository().findAll();
    }

    public List<Donation> listDonations(int donorId) {
        return donationRepository.findByDonor(donorId);
    }

    public Donation getDonation(int donationId) {
        return donationRepository.findById(donationId);
    }

    /** Runs the payment Strategy for the donation's method (DonationService is the Context). */
    public DonationProcessingResult payMoneyDonation(int donationId) {
        return donationService.processMoneyDonation(donationId);
    }

    /** Runs the payment Strategy with method-specific checkout inputs validated by the Strategy. */
    public DonationProcessingResult payMoneyDonation(int donationId, PaymentInput paymentInput) {
        return donationService.processMoneyDonation(donationId, paymentInput);
    }

    /**
     * Cancels without an owner check (admin use) through the facade, so a food donation's pickup task is
     * cancelled and the notifications are sent too. Returns false if the donation is no longer Posted.
     */
    public boolean cancelDonation(int donationId) {
        return facade.adminCancel(donationId);
    }

    /** Facade: create a money donation, pay it and build its receipt in one call. */
    public DonationWorkflowResult donateAndPay(DonationDetails details, ReceiptOptions options) {
        return facade.donateAndPay(details, options);
    }

    /** Facade: create a food donation (opens its pickup task) and notify the donor. Returns the donation id. */
    public int donateFood(DonationDetails details) {
        return facade.donateFood(details);
    }

    /**
     * Facade: cancel a donor's own donation, including its pickup task. Returns false if it is no longer Posted;
     * throws IllegalArgumentException if it is not this donor's.
     */
    public boolean cancelDonation(int donationId, int donorId) {
        return facade.cancelDonation(donationId, donorId);
    }

    /** Facade: marks overdue Posted food donations Expired. Returns how many were expired. */
    public int expireOverdue() {
        return facade.expireOverdueDonations();
    }

    // ---- admin (ManageDonationsView): AccessGuard checks the admin's MANAGE_DONATIONS permission ----------

    /** Every donation, newest first. */
    public List<Donation> listAllDonations() {
        requireManageDonations();
        return facade.listAllDonations();
    }

    public List<DonationStatus> listDonationStatuses() {
        requireManageDonations();
        return donationStatusRepository.findAll();
    }

    /** Cancels any donation (and its pickup task). Returns false if it is no longer Posted. */
    public boolean adminCancelDonation(int donationId) {
        requireManageDonations();
        return facade.adminCancel(donationId);
    }

    /** The admin's "Run expiry check". Returns how many donations were expired. */
    public int adminExpireOverdue() {
        requireManageDonations();
        return facade.expireOverdueDonations();
    }

    private void requireManageDonations() {
        if (guard == null) {
            throw new SecurityException("Access denied: admin donation tools need a logged-in session.");
        }
        guard.requireAdminPermission(AdminPermission.MANAGE_DONATIONS);
    }

    public List<FoodCategory> listFoodCategories() {
        return foodCategoryRepository.findAll();
    }

    public List<Unit> listUnits() {
        return unitRepository.findAll();
    }

    public Receipt createReceipt(int donationId) {
        return receiptService.createReceipt(donationId);
    }

    public String getReceiptText(int receiptId, ReceiptOptions options) {
        return receiptService.generateReceiptText(receiptId, options);
    }
}
