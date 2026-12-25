// Facade pattern - Facade
package foodbridge.patterns.facade;

import java.time.LocalDate;
import java.util.List;

import foodbridge.models.donations.Donation;
import foodbridge.models.donations.DonationDetails;
import foodbridge.models.donations.DonationProcessingResult;
import foodbridge.models.donations.FoodDonation;
import foodbridge.models.donations.Receipt;
import foodbridge.models.lookups.DonationStatus;
import foodbridge.patterns.adapter.DeliveryReceipt;
import foodbridge.patterns.adapter.NotificationChannel;
import foodbridge.patterns.decorator.ReceiptOptions;
import foodbridge.repositories.DonationRepository;
import foodbridge.repositories.DonationStatusRepository;
import foodbridge.repositories.PickupTaskRepository;
import foodbridge.repositories.PickupTaskRepository.CancelledTask;
import foodbridge.services.CommunicationService;
import foodbridge.services.DonationService;
import foodbridge.services.ReceiptService;

/**
 * FACADE. One simple entry point for the donation workflows that span several subsystems:
 * <ul>
 *   <li>DonationService (Factory Method client + Strategy context): creates and pays donations.</li>
 *   <li>ReceiptService (Decorator client): creates the receipt and builds its text.</li>
 *   <li>PickupTaskRepository: the pickup task that a food donation opens.</li>
 *   <li>CommunicationService (Adapter client): in-app notifications to the donor and volunteer.</li>
 *   <li>DonationRepository / DonationStatusRepository: loading, saving and cancelling donations.</li>
 * </ul>
 * The facade only calls the subsystems in the right order. The business rules (only Posted donations can be
 * paid or cancelled, a money donation must be paid before it has a receipt, ...) stay in the services and models.
 */
public class DonationWorkflowFacade {
    private final DonationService donationService;
    private final ReceiptService receiptService;
    private final PickupTaskRepository pickupTaskRepository;
    private final CommunicationService communicationService;
    private final DonationRepository donationRepository;
    private final DonationStatusRepository donationStatusRepository;

    /** The subsystems are passed in so tests can supply their own. */
    public DonationWorkflowFacade(DonationService donationService, ReceiptService receiptService,
            PickupTaskRepository pickupTaskRepository, CommunicationService communicationService,
            DonationRepository donationRepository, DonationStatusRepository donationStatusRepository) {
        this.donationService = donationService;
        this.receiptService = receiptService;
        this.pickupTaskRepository = pickupTaskRepository;
        this.communicationService = communicationService;
        this.donationRepository = donationRepository;
        this.donationStatusRepository = donationStatusRepository;
    }

    /** The default subsystems; DonationService shares the facade's DonationRepository. */
    public DonationWorkflowFacade() {
        this(new DonationRepository());
    }

    private DonationWorkflowFacade(DonationRepository donationRepository) {
        this(new DonationService(donationRepository), new ReceiptService(), new PickupTaskRepository(),
                new CommunicationService(), donationRepository, new DonationStatusRepository());
    }

    /**
     * Money donation in one call: create it (DonationService, "money"), pay it (DonationService runs the
     * payment Strategy), create the receipt and build its text (ReceiptService), then tell the donor
     * (CommunicationService, IN_APP).
     * A declined payment returns a failed result and the donation stays Posted. If the payment went through but the
     * receipt could not be built, the result is still successful (the donor has paid) with no receipt text,
     * and the message says so; the receipt can be opened later from "My donations".
     * A null options value means a plain receipt, with neither the thank-you nor the tax decorator.
     */
    public DonationWorkflowResult donateAndPay(DonationDetails details, ReceiptOptions options) {
        ReceiptOptions receiptOptions = options == null ? new ReceiptOptions(false, false) : options;
        int donationId = donationService.createDonation("money", details);
        int donorId = details.getDonor().getId();

        DonationProcessingResult payment = donationService.processMoneyDonation(donationId, details.getPaymentInput());
        if (!payment.isSuccessful()) {
            return new DonationWorkflowResult(donationId, false, null, null, payment.getMessage());
        }

        String receiptText = null;
        String message = payment.getMessage();
        try {
            Receipt receipt = receiptService.createReceipt(donationId);
            receiptText = receiptService.generateReceiptText(receipt.getId(), receiptOptions);
        } catch (RuntimeException e) {
            message = "Paid, but the receipt could not be created: " + e.getMessage();
        }
        notifyQuietly(donorId, "Donation #" + donationId + " received, ref " + payment.getReference() + ".");
        return new DonationWorkflowResult(donationId, true, payment.getReference(), receiptText, message);
    }

    /**
     * Food donation in one call: create it (DonationService, "food"; this already opens the pickup task through
     * PickupTaskRepository), then tell the donor (CommunicationService, IN_APP). Returns the donation id.
     */
    public int donateFood(DonationDetails details) {
        int donationId = donationService.createDonation("food", details);
        notifyQuietly(details.getDonor().getId(),
                "Food donation #" + donationId + " received. A volunteer will be asked to collect it.");
        return donationId;
    }

    /**
     * Cancels a donation for its donor. Throws IllegalArgumentException if the donation does not exist or is not
     * this donor's. Returns false if it is no longer Posted (so a paid donation stays non-cancellable).
     */
    public boolean cancelDonation(int donationId, int donorId) {
        Donation donation = requireDonation(donationId);
        if (donation.getDonor() == null || donation.getDonor().getId() != donorId) {
            throw new IllegalArgumentException("Donation " + donationId + " does not belong to this donor");
        }
        return cancel(donation);
    }

    /** The same cascade as cancelDonation without the owner check, for an admin. */
    public boolean adminCancel(int donationId) {
        return cancel(requireDonation(donationId));
    }

    /**
     * Marks every Posted food donation whose expiry date is before today as Expired (DonationRepository finds
     * them and saves the new status), cancels its open pickup task (PickupTaskRepository) and tells the donor
     * (CommunicationService). Returns how many were expired.
     * Meant to be called when a screen opens (admin ManageDonationsView, donor "My donations"); no scheduler.
     * A donation whose pickup task cannot be cancelled is left as it was (see closeTaskOrUndo) and is not
     * counted; the others are still processed.
     */
    public int expireOverdueDonations() {
        List<FoodDonation> overdue = donationRepository.findPostedFoodExpiredBefore(LocalDate.now());
        if (overdue.isEmpty()) {
            return 0;
        }
        DonationStatus expired = donationStatusRepository.findByName(DonationStatus.EXPIRED);
        if (expired == null) {
            throw new IllegalStateException("Donation status 'Expired' is missing; run database/seed.sql");
        }
        int count = 0;
        for (FoodDonation donation : overdue) {
            try {
                DonationStatus previous = donation.getStatus();
                donation.updateStatus(expired);
                donationRepository.save(donation);
                CancelledTask task = closeTaskOrUndo(donation, previous, "expired");
                notifyQuietly(donation.getDonor().getId(),
                        "Donation #" + donation.getId() + " expired before pickup");
                notifyTaskPeople(task, "Donation #" + donation.getId() + " expired before pickup, so your pickup task for it was cancelled.",
                        "Donation #" + donation.getId() + " expired before pickup, so the delivery planned for you was cancelled.");
                count++;
            } catch (RuntimeException e) {
                System.out.println("[DONATION WORKFLOW] Could not expire donation " + donation.getId() + ": "
                        + e.getMessage());
            }
        }
        return count;
    }

    /** Every donation, newest first (DonationRepository). */
    public List<Donation> listAllDonations() {
        return donationRepository.findAll();
    }

    // ---- steps shared by the workflows ----------------------------------------------------------

    /**
     * Donation.cancel (status lookup from DonationStatusRepository, save through DonationRepository), then for
     * a food donation its open pickup task (PickupTaskRepository), then the notifications (CommunicationService).
     */
    private boolean cancel(Donation donation) {
        DonationStatus cancelled = donationStatusRepository.findByName(DonationStatus.CANCELLED);
        if (cancelled == null) {
            throw new IllegalStateException("Donation status 'Cancelled' is missing; run database/seed.sql");
        }
        DonationStatus previous = donation.getStatus();
        if (!donation.cancel(cancelled)) {
            return false;
        }
        donationRepository.save(donation);

        CancelledTask task = null;
        if (donation instanceof FoodDonation) {
            task = closeTaskOrUndo(donation, previous, "cancelled");
        }
        notifyQuietly(donation.getDonor().getId(), "Donation #" + donation.getId() + " was cancelled.");
        notifyTaskPeople(task,
                "Donation #" + donation.getId() + " was cancelled, so your pickup task for it was cancelled too.",
                "Donation #" + donation.getId() + " was cancelled, so the delivery planned for you was cancelled.");
        return true;
    }

    /**
     * Cancels the saved food donation's open pickup task and returns who it involved (null if it had no open task).
     * If that fails the task is still open, so the donation is put back to its previous status and the failure is
     * thrown: the donation is never left cancelled/expired while volunteers can still accept its task.
     */
    private CancelledTask closeTaskOrUndo(Donation donation, DonationStatus previous, String what) {
        try {
            return cancelOpenPickupTask(donation.getId());
        } catch (RuntimeException e) {
            try {
                donation.updateStatus(previous);
                donationRepository.save(donation);
            } catch (RuntimeException undoFailure) {
                e.addSuppressed(undoFailure);
            }
            throw new IllegalStateException("Could not cancel the pickup task, so donation " + donation.getId()
                    + " was not " + what + ": " + e.getMessage(), e);
        }
    }

    /**
     * Cancels the food donation's open pickup task through PickupTaskRepository and returns the id of the volunteer
     * who had accepted it and the beneficiary it was for, or null if it had no open task. Throws if the update fails.
     */
    private CancelledTask cancelOpenPickupTask(int donationId) {
        return pickupTaskRepository.cancelOpenTask(donationId);
    }

    /** Tells the volunteer who had accepted the cancelled task and the beneficiary it was for (each only if there is one). */
    private void notifyTaskPeople(CancelledTask task, String volunteerText, String beneficiaryText) {
        if (task == null) {
            return;
        }
        if (task.volunteerId() != null) {
            notifyQuietly(task.volunteerId(), volunteerText);
        }
        if (task.beneficiaryId() != null) {
            notifyQuietly(task.beneficiaryId(), beneficiaryText);
        }
    }

    private Donation requireDonation(int donationId) {
        Donation donation = donationRepository.findById(donationId);
        if (donation == null) {
            throw new IllegalArgumentException("No donation with id " + donationId);
        }
        return donation;
    }

    /** IN_APP notification that never fails the workflow: a problem is logged and ignored. */
    private void notifyQuietly(int userId, String body) {
        try {
            DeliveryReceipt receipt = communicationService.notifyUser(userId, "Donation update", body,
                    NotificationChannel.IN_APP);
            if (receipt != null && !receipt.isSent()) {
                System.out.println("[DONATION WORKFLOW] Notification not delivered: " + receipt);
            }
        } catch (RuntimeException e) {
            System.out.println("[DONATION WORKFLOW] Could not notify user " + userId + ": " + e.getMessage());
        }
    }
}
