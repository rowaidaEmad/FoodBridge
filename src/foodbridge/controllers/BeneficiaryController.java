package foodbridge.controllers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import foodbridge.models.donations.FoodDonation;
import foodbridge.models.enums.AdminPermission;
import foodbridge.models.lookups.FoodCategory;
import foodbridge.models.lookups.Unit;
import foodbridge.models.operations.Distribution;
import foodbridge.models.operations.DonationRequest;
import foodbridge.models.users.Beneficiary;
import foodbridge.models.users.User;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.adapter.NotificationChannel;
import foodbridge.patterns.proxy.AccessGuard;
import foodbridge.patterns.proxy.remote.AdminOperationsFactory;
import foodbridge.repositories.DistributionRepository;
import foodbridge.repositories.DonationRepository;
import foodbridge.repositories.DonationRequestRepository;
import foodbridge.repositories.FoodCategoryRepository;
import foodbridge.repositories.UnitRepository;
import foodbridge.repositories.UserRepository;
import foodbridge.services.CommunicationService;

/**
 * Beneficiary MVC workflows. All public operations enforce AccessGuard session and
 * MANAGE_BENEFICIARIES permissions (supporting local or remote gRPC AdminOperations).
 */
public class BeneficiaryController {
    private final AccessGuard guard;
    private final CommunicationService communication = new CommunicationService();
    private final DonationRequestRepository requestRepository;
    private final DistributionRepository distributionRepository;
    private final UserRepository users;
    private final FoodCategoryRepository categories;
    private final UnitRepository units;
    private final DonationRepository donations;

    public BeneficiaryController(AuthController auth) {
        this(auth, new DonationRequestRepository(), new DistributionRepository(), new UserRepository(),
                new FoodCategoryRepository(), new UnitRepository(), new DonationRepository());
    }

    public BeneficiaryController(AuthController auth, DonationRequestRepository requests,
            DistributionRepository distributions, UserRepository users, FoodCategoryRepository categories,
            UnitRepository units, DonationRepository donations) {
        this.guard = new AccessGuard(Objects.requireNonNull(auth), AdminOperationsFactory.create());
        this.requestRepository = Objects.requireNonNull(requests);
        this.distributionRepository = Objects.requireNonNull(distributions);
        this.users = Objects.requireNonNull(users);
        this.categories = Objects.requireNonNull(categories);
        this.units = Objects.requireNonNull(units);
        this.donations = Objects.requireNonNull(donations);
    }

    public Beneficiary getProfile() {
        Beneficiary current = guard.requireActiveBeneficiary();
        return beneficiary(current.getId());
    }

    public void updateProfile(int householdSize, String needs) {
        Beneficiary profile = getProfile();
        profile.setHouseholdSize(householdSize);
        String value = needs == null ? "" : needs.trim();
        users.updateBeneficiaryProfile(profile.getId(), householdSize, value);
        Beneficiary session = guard.requireActiveBeneficiary();
        session.setHouseholdSize(householdSize);
        session.updateNeeds(value);
    }

    public void submitRequest(DonationRequest request) {
        Beneficiary owner = getProfile();
        if (request == null || request.getCategory() == null || request.getUnit() == null) {
            throw new IllegalArgumentException("Choose a category and unit.");
        }
        FoodCategory category = categories.findById(request.getCategory().getId());
        Unit unit = units.findById(request.getUnit().getId());
        if (category == null || unit == null) {
            throw new IllegalArgumentException("The category or unit no longer exists. Refresh the form.");
        }
        DonationRequest item = new DonationRequest(owner, category, request.getQuantity(), unit);
        requestRepository.add(item);
        request.setId(item.getId());
    }

    public void cancelOwnRequest(int requestId) {
        if (!requestRepository.cancelPending(requestId, getProfile().getId())) {
            throw new IllegalArgumentException("Only your own pending requests can be cancelled. Refresh the list.");
        }
    }

    public List<DonationRequest> listRequests(int beneficiaryId) {
        guard.requireSelfBeneficiaryOrAdmin(beneficiaryId, AdminPermission.MANAGE_BENEFICIARIES);
        return requestRepository.findByBeneficiary(beneficiaryId);
    }

    public List<DonationRequest> listMyRequests() {
        return listRequests(getProfile().getId());
    }

    public List<DonationRequest> listAllRequests() {
        guard.requireAdminPermission(AdminPermission.MANAGE_BENEFICIARIES);
        return requestRepository.findAll();
    }

    /** Returns whether the notification succeeded. A failed write throws before notifying. */
    public boolean updateRequestStatus(int requestId, String status) {
        guard.requireAdminPermission(AdminPermission.MANAGE_BENEFICIARIES);
        if (!"APPROVED".equals(status) && !"REJECTED".equals(status)) {
            throw new IllegalArgumentException("Choose APPROVED or REJECTED.");
        }
        DonationRequest request = requestRepository.findById(requestId);
        if (request == null || !requestRepository.decidePending(requestId, status)) {
            throw new IllegalArgumentException("Request was already decided or no longer exists. Refresh the list.");
        }
        return notifyRequest(request, status);
    }

    public boolean undoRequestDecision(int requestId, String decision) {
        guard.requireAdminPermission(AdminPermission.MANAGE_BENEFICIARIES);
        DonationRequest request = requestRepository.findById(requestId);
        if (request == null || !("APPROVED".equals(decision) || "REJECTED".equals(decision))
                || !requestRepository.revertToPending(requestId, decision)) {
            throw new IllegalStateException("This decision is no longer current. Refresh the request list.");
        }
        return notifyRequest(request, "PENDING");
    }

    private boolean notifyRequest(DonationRequest request, String status) {
        return notifyBeneficiary(request.getBeneficiary().getId(), "Request #" + request.getId(),
                "Your request for " + request.getCategory().getName() + " is now " + status + ".");
    }

    private boolean notifyBeneficiary(int recipient, String subject, String body) {
        // The decision or delivery has already been saved. Never retry the write for a failed alert.
        try {
            return communication.notifyUser(recipient, subject, body, NotificationChannel.IN_APP).isSent();
        } catch (RuntimeException failure) {
            System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING,
                    "Could not send beneficiary notification", failure);
            return false;
        }
    }

    public List<Distribution> listDistributions(int beneficiaryId) {
        guard.requireSelfBeneficiaryOrAdmin(beneficiaryId, AdminPermission.MANAGE_BENEFICIARIES);
        return distributionRepository.findByBeneficiary(beneficiaryId);
    }

    public List<Distribution> listMyDistributions() {
        return listDistributions(getProfile().getId());
    }

    public List<Beneficiary> listBeneficiaries() {
        guard.requireAdminPermission(AdminPermission.MANAGE_BENEFICIARIES);
        return users.findAll().stream().filter(u -> u instanceof Beneficiary).map(u -> (Beneficiary) u).toList();
    }

    public List<Volunteer> listVolunteers() {
        guard.requireAdminPermission(AdminPermission.MANAGE_BENEFICIARIES);
        return users.findAll().stream().filter(u -> u instanceof Volunteer && u.isActive())
                .map(u -> (Volunteer) u).toList();
    }

    public List<FoodCategory> listCategories() {
        guard.requireBeneficiaryOrAdminPermission(AdminPermission.MANAGE_BENEFICIARIES);
        return categories.findAll();
    }

    public List<Unit> listUnits() {
        guard.requireBeneficiaryOrAdminPermission(AdminPermission.MANAGE_BENEFICIARIES);
        return units.findAll();
    }

    public List<FoodDonation> listFoodDonations() {
        guard.requireAdminPermission(AdminPermission.MANAGE_BENEFICIARIES);
        return donations.findFoodDonations();
    }

    public boolean recordDistribution(int beneficiaryId, int donationId, Integer volunteerId,
            LocalDate date, BigDecimal quantity) {
        return recordDistribution(beneficiaryId, donationId, volunteerId, date, quantity, null);
    }

    public static boolean matchesRequest(FoodDonation food, DonationRequest request) {
        return food.getItems().stream().anyMatch(item ->
                item.getCategory().getId() == request.getCategory().getId()
                && item.getUnit().getId() == request.getUnit().getId());
    }

    public boolean recordDistribution(int beneficiaryId, int donationId, Integer volunteerId,
            LocalDate date, BigDecimal quantity, Integer requestId) {
        guard.requireAdminPermission(AdminPermission.MANAGE_BENEFICIARIES);
        if (date == null || date.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Delivery date must be today or earlier.");
        }
        Beneficiary recipient = beneficiary(beneficiaryId);
        if (!recipient.isActive()) {
            throw new IllegalArgumentException("Choose an active beneficiary.");
        }
        if (donationId <= 0) {
            throw new IllegalArgumentException("Choose a food donation.");
        }
        FoodDonation food = donations.findFoodById(donationId);
        if (food == null) {
            throw new IllegalArgumentException("Food donation no longer exists or was cancelled.");
        }
        if (requestId != null) {
            DonationRequest request = requestRepository.findById(requestId);
            if (request == null || !"APPROVED".equals(request.getStatus())
                    || request.getBeneficiary().getId() != beneficiaryId || !matchesRequest(food, request)) {
                throw new IllegalArgumentException(
                        "Check the approved request, recipient and donation. Refresh the form.");
            }
        }
        Volunteer volunteer = null;
        if (volunteerId != null) {
            User candidate = users.findById(volunteerId);
            if (!(candidate instanceof Volunteer) || !candidate.isActive()) {
                throw new IllegalArgumentException("Choose an active volunteer.");
            }
            volunteer = (Volunteer) candidate;
        }
        distributionRepository.add(new Distribution(food, recipient, volunteer, date, quantity));
        return notifyBeneficiary(beneficiaryId, "Distribution recorded",
                "A delivery from donation #" + donationId + " was recorded for you on " + date + ".");
    }

    private Beneficiary beneficiary(int id) {
        User user = users.findById(id);
        if (!(user instanceof Beneficiary)) {
            throw new IllegalArgumentException("Beneficiary no longer exists.");
        }
        return (Beneficiary) user;
    }
}
