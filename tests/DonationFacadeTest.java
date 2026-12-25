import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import foodbridge.controllers.AuthController;
import foodbridge.controllers.DonationController;
import foodbridge.controllers.NotificationController;
import foodbridge.controllers.PickupController;
import foodbridge.models.donations.Donation;
import foodbridge.models.donations.DonationDetails;
import foodbridge.models.donations.MoneyDonation;
import foodbridge.models.donations.PaymentInput;
import foodbridge.models.donations.FoodItem;
import foodbridge.models.lookups.Area;
import foodbridge.models.lookups.DonationStatus;
import foodbridge.models.operations.Notification;
import foodbridge.models.operations.PickupTask;
import foodbridge.models.users.Admin;
import foodbridge.models.users.Beneficiary;
import foodbridge.models.users.Donor;
import foodbridge.models.users.User;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.decorator.ReceiptOptions;
import foodbridge.patterns.facade.DonationWorkflowFacade;
import foodbridge.patterns.facade.DonationWorkflowResult;
import foodbridge.patterns.singleton.DatabaseManager;
import foodbridge.repositories.AdminRepository;
import foodbridge.repositories.AreaRepository;
import foodbridge.repositories.DonationRepository;
import foodbridge.repositories.FoodCategoryRepository;
import foodbridge.repositories.UnitRepository;
import foodbridge.repositories.UserRepository;
import foodbridge.views.admin.ManageDonationsView;

/** Integration tests for DonationWorkflowFacade and the admin donation methods. Never run against application data. */
public class DonationFacadeTest {
    private static final String PASSWORD = "secret123";
    private static int assertions;
    private static final UserRepository users = new UserRepository();
    private static final DonationController donations = new DonationController();
    private static final AuthController helperAdminAuth = new AuthController();
    private static final PickupController pickups = new PickupController(helperAdminAuth);
    private static final NotificationController notifications = new NotificationController(helperAdminAuth);
    private static final DonationWorkflowFacade facade = new DonationWorkflowFacade();

    static void check(boolean ok, String message) {
        assertions++;
        if (!ok) throw new AssertionError(message);
    }

    static void rejects(Runnable action, String message) {
        assertions++;
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError(message);
    }

    static void denied(Runnable action, String message) {
        assertions++;
        try {
            action.run();
        } catch (SecurityException expected) {
            return;
        }
        throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        try (Connection c = DatabaseManager.getInstance().getConnection()) {
            if (!"foodbridge_donationfacade_test".equals(c.getCatalog())) {
                throw new IllegalStateException("Refusing to modify a non-test database");
            }
        }
        Donor donor = add(new Donor(), "donor");
        Donor otherDonor = add(new Donor(), "other-donor");
        Volunteer volunteer = new Volunteer();
        volunteer.setHasTransport(true);
        add(volunteer, "volunteer");
        Beneficiary beneficiary = new Beneficiary();
        beneficiary.setHouseholdSize(3);
        add(beneficiary, "beneficiary"); // pickup tasks are created for an active beneficiary, so add one first
        Area area = new AreaRepository().findAll().get(0);

        Admin helperAdmin = new Admin();
        helperAdmin.setName("Helper Admin");
        helperAdmin.changeEmail("helper-admin@example.test");
        helperAdmin.setArea(area);
        helperAdminAuth.register(helperAdmin, PASSWORD);
        AdminRepository adminRepo = new AdminRepository();
        adminRepo.addPermission(helperAdmin.getId(), "MANAGE_VOLUNTEERS");
        adminRepo.addPermission(helperAdmin.getId(), "SEND_BROADCASTS");
        helperAdminAuth.login("helper-admin@example.test", PASSWORD);

        donateAndPay(donor);
        declinedAndInvalidPayments(donor);
        paymentInputValidation(donor);
        donateFoodAndCancel(donor, otherDonor, volunteer, beneficiary, area);
        cancelRules(donor, otherDonor);
        expiry(donor, volunteer, beneficiary, area);
        lifecycle(donor, volunteer, beneficiary, area);
        adminPermission(donor);
        moneySummary(donor);
        System.out.println("PASS: " + assertions + " donation facade assertions.");
        System.exit(0);
    }

    private static <T extends User> T add(T user, String name) {
        user.setName("Test " + name);
        user.changeEmail(name + "@example.test");
        user.setPasswordHash("test-only");
        users.add(user);
        return user;
    }

    private static DonationDetails money(Donor who, String amount, String method) {
        DonationDetails details = new DonationDetails();
        details.setDonor(who);
        details.setAmount(new BigDecimal(amount));
        details.setMethod(method);
        return details;
    }

    private static DonationDetails food(Donor who, Area area) {
        FoodItem item = new FoodItem();
        item.setName("Rice");
        item.setQuantity(4);
        item.setCategory(new FoodCategoryRepository().findAll().get(0));
        item.setUnit(new UnitRepository().findAll().get(0));
        DonationDetails details = new DonationDetails();
        details.setDonor(who);
        details.setItems(List.of(item));
        details.setArea(area);
        return details;
    }

    private static String statusOf(int donationId) {
        return donations.getDonation(donationId).getStatus().getName();
    }

    private static List<String> taskStatuses(int donationId) throws Exception {
        List<String> found = new ArrayList<>();
        try (Connection c = DatabaseManager.getInstance().getConnection();
                PreparedStatement ps = c.prepareStatement(
                        "SELECT status FROM pickup_tasks WHERE food_donation_id = ? ORDER BY id")) {
            ps.setInt(1, donationId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    found.add(rs.getString(1));
                }
            }
        }
        return found;
    }

    private static int count(String sql, int param) throws Exception {
        try (Connection c = DatabaseManager.getInstance().getConnection();
                PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static boolean notified(int userId, String text) {
        for (Notification n : notifications.listForUser(userId)) {
            if (n.getMessage() != null && n.getMessage().contains(text)) {
                return true;
            }
        }
        return false;
    }

    private static void setExpiry(int donationId, LocalDate date) throws Exception {
        try (Connection c = DatabaseManager.getInstance().getConnection();
                PreparedStatement ps = c.prepareStatement(
                        "UPDATE food_donations SET expiry_date = ? WHERE donation_id = ?")) {
            ps.setDate(1, java.sql.Date.valueOf(date));
            ps.setInt(2, donationId);
            ps.executeUpdate();
        }
    }

    private static void donateAndPay(Donor donor) {
        int notificationsBefore = notifications.listForUser(donor.getId()).size();
        DonationWorkflowResult result = donations.donateAndPay(money(donor, "120.50", "cash"),
                new ReceiptOptions(true, true));
        check(result.isSuccessful(), "donateAndPay succeeds");
        check(DonationStatus.PAID.equals(statusOf(result.getDonationId())), "The donation is Paid");
        check(result.getPaymentReference() != null && result.getPaymentReference().startsWith("CASH-"),
                "The payment reference is set");
        check(result.getReceiptText() != null, "A receipt text is returned");
        check(result.getReceiptText().contains("Thank you for your donation"), "The receipt has the thank-you line");
        check(result.getReceiptText().contains("Tax information"), "The receipt has the tax line");
        check(notifications.listForUser(donor.getId()).size() == notificationsBefore + 1,
                "The donor gets one new notification");
        check(notified(donor.getId(), "Donation #" + result.getDonationId()), "The notification names the donation");

        DonationWorkflowResult plain = donations.donateAndPay(money(donor, "10", "online"), null);
        check(plain.isSuccessful() && plain.getReceiptText() != null, "Null options give a plain receipt");
        check(!plain.getReceiptText().contains("Thank you for your donation")
                && !plain.getReceiptText().contains("Tax information"), "A plain receipt has neither decorator");
    }

    private static void declinedAndInvalidPayments(Donor donor) throws Exception {
        // The gateway declines an amount over its limit: the donation was created, so it stays Posted.
        DonationWorkflowResult declined = donations.donateAndPay(money(donor, "100001", "online"),
                new ReceiptOptions(true, true));
        check(!declined.isSuccessful(), "A declined payment gives a failed result");
        check(declined.getMessage() != null && declined.getMessage().contains("declined"), "The result says why");
        check(declined.getPaymentReference() == null && declined.getReceiptText() == null,
                "A declined payment has no reference or receipt text");
        check(DonationStatus.POSTED.equals(statusOf(declined.getDonationId())), "A declined donation stays Posted");
        check(count("SELECT COUNT(*) FROM receipts WHERE donation_id = ?", declined.getDonationId()) == 0,
                "A declined payment creates no receipt row");

        // An amount of 0 or less is refused before anything is saved.
        int before = donations.listDonations(donor.getId()).size();
        rejects(() -> donations.donateAndPay(money(donor, "0", "cash"), new ReceiptOptions(true, true)),
                "A zero amount is rejected");
        rejects(() -> donations.donateAndPay(money(donor, "-5", "cash"), new ReceiptOptions(true, true)),
                "A negative amount is rejected");
        check(donations.listDonations(donor.getId()).size() == before, "A rejected amount saves no donation");
    }

    private static void donateFoodAndCancel(Donor donor, Donor otherDonor, Volunteer volunteer,
            Beneficiary beneficiary, Area area)
            throws Exception {
        int notificationsBefore = notifications.listForUser(donor.getId()).size();
        int id = donations.donateFood(food(donor, area));
        check(taskStatuses(id).equals(List.of("PENDING")), "donateFood opens exactly one PENDING pickup task");
        check(notifications.listForUser(donor.getId()).size() == notificationsBefore + 1,
                "donateFood notifies the donor");

        rejects(() -> donations.cancelDonation(id, otherDonor.getId()), "Another donor cannot cancel it");
        check(DonationStatus.POSTED.equals(statusOf(id)) && taskStatuses(id).equals(List.of("PENDING")),
                "A rejected cancel changes nothing");

        check(donations.cancelDonation(id, donor.getId()), "The owner can cancel a Posted food donation");
        check(DonationStatus.CANCELLED.equals(statusOf(id)), "The donation is Cancelled");
        check(taskStatuses(id).equals(List.of("CANCELLED")), "The pickup task is CANCELLED too");
        check(notified(donor.getId(), "Donation #" + id + " was cancelled"), "The donor is told about the cancel");
        check(notified(beneficiary.getId(), "Donation #" + id + " was cancelled"),
                "The beneficiary is told the delivery was cancelled");
        for (PickupTask t : pickups.listAvailable(volunteer.getId(), area.getId())) {
            check(t.getDonation().getId() != id, "A cancelled task is no longer offered to volunteers");
        }
        check(!donations.cancelDonation(id, donor.getId()), "A second cancel returns false");

        // A task a volunteer already accepted is cancelled and the volunteer is told.
        int accepted = donations.donateFood(food(donor, area));
        PickupTask task = null;
        for (PickupTask t : pickups.listAvailable(volunteer.getId(), area.getId())) {
            if (t.getDonation().getId() == accepted) {
                task = t;
            }
        }
        check(task != null, "The new task is offered to the volunteer");
        check(pickups.acceptTask(task.getId(), volunteer.getId()), "The volunteer accepts it");
        check(taskStatuses(accepted).equals(List.of("ASSIGNED")), "The task is ASSIGNED");
        check(donations.cancelDonation(accepted), "An admin cancel (cancelDonation(int)) runs the cascade");
        check(taskStatuses(accepted).equals(List.of("CANCELLED")), "The accepted task is CANCELLED");
        check(notified(volunteer.getId(), "Donation #" + accepted), "The volunteer is told");
    }

    private static void cancelRules(Donor donor, Donor otherDonor) {
        DonationWorkflowResult paid = donations.donateAndPay(money(donor, "50", "check"), null);
        check(paid.isSuccessful(), "A paid donation exists");
        check(!donations.cancelDonation(paid.getDonationId(), donor.getId()), "A Paid donation cannot be cancelled");
        check(!donations.cancelDonation(paid.getDonationId()), "An admin cannot cancel a Paid donation either");
        check(DonationStatus.PAID.equals(statusOf(paid.getDonationId())), "It stays Paid");

        int posted = donations.createDonation("money", money(donor, "20", "cash"));
        rejects(() -> donations.cancelDonation(posted, otherDonor.getId()), "Another donor's donation is rejected");
        check(DonationStatus.POSTED.equals(statusOf(posted)), "It stays Posted");
        check(donations.cancelDonation(posted, donor.getId()), "A Posted money donation can be cancelled");
        rejects(() -> donations.cancelDonation(999999, donor.getId()), "A missing donation is rejected");
        rejects(() -> donations.cancelDonation(999999), "A missing donation is rejected for the admin too");
    }

    private static void expiry(Donor donor, Volunteer volunteer, Beneficiary beneficiary, Area area)
            throws Exception {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        int overdue = donations.donateFood(food(donor, area));
        setExpiry(overdue, yesterday);
        int overdueAccepted = donations.donateFood(food(donor, area));
        setExpiry(overdueAccepted, yesterday);
        for (PickupTask t : pickups.listAvailable(volunteer.getId(), area.getId())) {
            if (t.getDonation().getId() == overdueAccepted) {
                check(pickups.acceptTask(t.getId(), volunteer.getId()), "The volunteer accepts the overdue task");
            }
        }
        int future = donations.donateFood(food(donor, area));
        setExpiry(future, LocalDate.now().plusDays(3));
        int today = donations.donateFood(food(donor, area));
        setExpiry(today, LocalDate.now());
        int noExpiry = donations.donateFood(food(donor, area));
        int cancelled = donations.donateFood(food(donor, area));
        setExpiry(cancelled, yesterday);
        check(donations.cancelDonation(cancelled), "A cancelled food donation");
        int moneyPosted = donations.createDonation("money", money(donor, "5", "cash"));
        int moneyPaid = donations.donateAndPay(money(donor, "5", "cash"), null).getDonationId();

        int expired = donations.expireOverdue();
        check(expired == 2, "Only the two overdue Posted food donations are expired, got " + expired);
        check(DonationStatus.EXPIRED.equals(statusOf(overdue)), "The overdue donation is Expired");
        check(DonationStatus.EXPIRED.equals(statusOf(overdueAccepted)), "The overdue accepted donation is Expired");
        check(taskStatuses(overdue).equals(List.of("CANCELLED")), "Its pickup task is CANCELLED");
        check(taskStatuses(overdueAccepted).equals(List.of("CANCELLED")), "The accepted pickup task is CANCELLED");
        check(notified(donor.getId(), "Donation #" + overdue + " expired before pickup"), "The donor is told");
        check(notified(beneficiary.getId(), "Donation #" + overdue + " expired before pickup"),
                "The beneficiary is told the delivery was cancelled");
        check(notified(volunteer.getId(), "Donation #" + overdueAccepted + " expired before pickup"),
                "The volunteer who had accepted the task is told");
        check(DonationStatus.POSTED.equals(statusOf(future)), "A future expiry stays Posted");
        check(DonationStatus.POSTED.equals(statusOf(today)), "Expiring today is not yet overdue");
        check(DonationStatus.POSTED.equals(statusOf(noExpiry)), "No expiry date stays Posted");
        check(taskStatuses(future).equals(List.of("PENDING")), "Its task stays PENDING");
        check(DonationStatus.CANCELLED.equals(statusOf(cancelled)), "A Cancelled donation is not touched");
        check(DonationStatus.POSTED.equals(statusOf(moneyPosted)), "A money donation never expires");
        check(DonationStatus.PAID.equals(statusOf(moneyPaid)), "A paid donation is not touched");
        check(donations.expireOverdue() == 0, "A second run finds nothing");
        check(facade.expireOverdueDonations() == 0, "The facade agrees");
        Donation expiredDonation = donations.getDonation(overdue);
        check(!donations.cancelDonation(expiredDonation.getId()), "An Expired donation cannot be cancelled");
    }

    /** Pickup and delivery move the donation to Picked up and Delivered, which stops cancel and expiry. */
    private static void lifecycle(Donor donor, Volunteer volunteer, Beneficiary beneficiary, Area area)
            throws Exception {
        int id = donations.donateFood(food(donor, area));
        PickupTask task = null;
        for (PickupTask t : pickups.listAvailable(volunteer.getId(), area.getId())) {
            if (t.getDonation().getId() == id) {
                task = t;
            }
        }
        check(task != null, "The lifecycle task is offered");
        check(pickups.acceptTask(task.getId(), volunteer.getId()), "The volunteer accepts it");
        check(DonationStatus.POSTED.equals(statusOf(id)), "Accepting does not change the donation");
        pickups.markPickedUp(task.getId(), volunteer.getId());
        check(DonationStatus.PICKED_UP.equals(statusOf(id)), "Pickup moves the donation to Picked up");
        check(!donations.cancelDonation(id, donor.getId()), "A picked up donation cannot be cancelled");
        check(!donations.cancelDonation(id), "...not even by an admin");
        check(taskStatuses(id).equals(List.of("PICKED_UP")), "Its task carries on");
        setExpiry(id, LocalDate.now().minusDays(1));
        check(donations.expireOverdue() == 0, "A picked up donation does not expire");
        check(DonationStatus.PICKED_UP.equals(statusOf(id)), "It stays Picked up");

        pickups.markDelivered(task.getId(), volunteer.getId());
        check(DonationStatus.DELIVERED.equals(statusOf(id)), "Delivery moves the donation to Delivered");
        check(notified(beneficiary.getId(), "Food from donation #" + id + " was delivered to you"),
                "The beneficiary is told about the delivery");
        check(donations.expireOverdue() == 0 && DonationStatus.DELIVERED.equals(statusOf(id)),
                "A delivered donation does not expire");
        check(!donations.cancelDonation(id), "A delivered donation cannot be cancelled");

        // The beneficiary delivery list hides Expired and Cancelled donations but keeps the others.
        DonationRepository repository = new DonationRepository();
        int expiredId = donations.donateFood(food(donor, area));
        setExpiry(expiredId, LocalDate.now().minusDays(2));
        check(donations.expireOverdue() == 1, "One more donation expires");
        check(repository.findFoodById(expiredId) == null, "An Expired donation is not offered to beneficiaries");
        check(repository.findFoodDonations().stream().noneMatch(f -> f.getId() == expiredId),
                "...nor listed");
        check(repository.findFoodById(id) != null, "A Delivered donation is still found");
    }

    /** The admin screen's totals: paid money counts as received, Posted unpaid as awaiting; the rest is ignored. */
    private static void moneySummary(Donor donor) {
        List<Donation> list = new ArrayList<>();
        list.add(moneyDonation(donor, 100.50, true, DonationStatus.PAID));
        list.add(moneyDonation(donor, 50, true, DonationStatus.PAID));
        list.add(moneyDonation(donor, 20, false, DonationStatus.POSTED));
        list.add(moneyDonation(donor, 99, false, DonationStatus.CANCELLED));
        list.add(new foodbridge.models.donations.FoodDonation(donor));
        String text = ManageDonationsView.moneySummary(list);
        check(text.contains("Money received: 150.50 (2 paid donations)"), "Paid money is added up: " + text);
        check(text.contains("Awaiting payment: 20.00 (1 posted donation)"), "Posted unpaid money is separate: " + text);
        check(ManageDonationsView.moneySummary(List.of()).contains("Money received: 0.00 (0 paid donations)"),
                "An empty list shows zero");
        check(foodbridge.models.donations.MoneyTotals.of(list).format("Total given")
                .startsWith("Total given: 150.50 (2 paid donations)     Awaiting payment: 20.00 (1 posted donation)"),
                "The donor's own total line");
        check(foodbridge.models.donations.MoneyTotals.of(List.of()).isEmpty(), "No donations means empty totals");
        Donor other = new Donor();
        other.setId(donor.getId() + 1000);
        other.setName("Other donor");
        List<Donation> mixed = new ArrayList<>(list);
        mixed.add(moneyDonation(other, 300, true, DonationStatus.PAID));
        String perDonor = ManageDonationsView.donorTotals(mixed);
        check(perDonor.indexOf("Other donor") >= 0 && perDonor.indexOf("Other donor") < perDonor.indexOf(donor.getName()),
                "The biggest paid donor is listed first: " + perDonor);
        check(perDonor.contains("paid 300.00 (1 donation), awaiting payment 0.00"), "Other donor's totals: " + perDonor);
        check(perDonor.contains("paid 150.50 (2 donations), awaiting payment 20.00"),
                "The donor's paid and awaiting totals; the cancelled one is ignored: " + perDonor);
        check(ManageDonationsView.donorTotals(List.of()).equals("No money donations yet."), "Empty list message");
        String real = ManageDonationsView.moneySummary(facade.listAllDonations());
        check(!real.contains("Money received: 0.00 (0 paid"), "The real list has paid money: " + real);
    }

    private static MoneyDonation moneyDonation(Donor donor, double amount, boolean paid, String status) {
        MoneyDonation m = new MoneyDonation(donor);
        m.setAmount(amount);
        m.setMethod("cash");
        if (paid) {
            m.markAsPaid("REF-" + amount);
        }
        m.updateStatus(new DonationStatus(1, status));
        return m;
    }

    private static void adminPermission(Donor donor) {
        AuthController adminSession = new AuthController();
        Admin admin = new Admin();
        admin.setName("Test admin");
        admin.changeEmail("admin@example.test");
        adminSession.register(admin, PASSWORD);
        adminSession.login("admin@example.test", PASSWORD);
        DonationController managed = new DonationController(adminSession);

        denied(managed::listAllDonations, "An admin without MANAGE_DONATIONS cannot list donations");
        denied(managed::listDonationStatuses, "...or list statuses");
        denied(managed::adminExpireOverdue, "...or run the expiry check");
        int posted = donations.createDonation("money", money(donor, "7", "cash"));
        denied(() -> managed.adminCancelDonation(posted), "...or cancel a donation");
        check(DonationStatus.POSTED.equals(statusOf(posted)), "A denied cancel changes nothing");

        new AdminRepository().addPermission(admin.getId(), "MANAGE_DONATIONS");
        check(!managed.listAllDonations().isEmpty(), "With MANAGE_DONATIONS the admin lists donations");
        check(managed.listDonationStatuses().size() >= 5, "...and the donation statuses");
        check(managed.adminExpireOverdue() == 0, "...and runs the expiry check");
        check(managed.adminCancelDonation(posted), "...and cancels a donation");
        check(DonationStatus.CANCELLED.equals(statusOf(posted)), "The cancel is saved");

        AuthController donorSession = new AuthController();
        Donor sessionDonor = new Donor();
        sessionDonor.setName("Test session donor");
        sessionDonor.changeEmail("session-donor@example.test");
        donorSession.register(sessionDonor, PASSWORD);
        donorSession.login("session-donor@example.test", PASSWORD);
        denied(new DonationController(donorSession)::listAllDonations, "A donor cannot use the admin methods");
        denied(new DonationController(new AuthController())::listAllDonations, "Nobody logged in is refused");
        denied(donations::listAllDonations, "The no-argument controller has no admin access");
        denied(() -> donations.adminCancelDonation(posted), "...for cancelling either");
        adminSession.logout();
        denied(managed::listAllDonations, "After logout the admin is refused");
    }

    private static void paymentInputValidation(Donor donor) {
        // Online: rejects wrong char count/type, accepts ANY 16 digits (no Luhn check)
        DonationDetails badCardLen = money(donor, "100", "online");
        badCardLen.setPaymentInput(PaymentInput.online("Demo Donor", "12345678", "08/28", "123"));
        DonationWorkflowResult rBadLen = donations.donateAndPay(badCardLen, new ReceiptOptions(false, false));
        check(!rBadLen.isSuccessful() && rBadLen.getMessage().contains("16 digits"),
                "Online payment with short card number must be declined");

        DonationDetails badCardType = money(donor, "100", "online");
        badCardType.setPaymentInput(PaymentInput.online("Demo Donor", "1234ABCD56789012", "08/28", "123"));
        check(!donations.donateAndPay(badCardType, new ReceiptOptions(false, false)).isSuccessful(),
                "Online payment with letters in card number must be declined");

        DonationDetails badCvv = money(donor, "100", "online");
        badCvv.setPaymentInput(PaymentInput.online("Demo Donor", "1111 2222 3333 4444", "08/28", "12"));
        check(!donations.donateAndPay(badCvv, new ReceiptOptions(false, false)).isSuccessful(),
                "Online payment with 2-digit CVV must be declined");

        DonationDetails validOnline = money(donor, "100", "online");
        validOnline.setPaymentInput(PaymentInput.online("Demo Donor", "1111 2222 3333 4444", "08/28", "123"));
        DonationWorkflowResult rOnline = donations.donateAndPay(validOnline, new ReceiptOptions(false, false));
        check(rOnline.isSuccessful() && rOnline.getMessage().contains("4444"),
                "Any 16-digit card number should succeed without enforcing real Luhn checksum");

        // Check: rejects non-digits or <6 digits, accepts 6-12 digits + bank name
        DonationDetails badCheck = money(donor, "200", "check");
        badCheck.setPaymentInput(PaymentInput.check("12AB", "CIB Bank"));
        check(!donations.donateAndPay(badCheck, new ReceiptOptions(false, false)).isSuccessful(),
                "Check number with non-digits / <6 chars must be declined");

        DonationDetails validCheck = money(donor, "200", "check");
        validCheck.setPaymentInput(PaymentInput.check("12345678", "CIB Bank"));
        DonationWorkflowResult rCheck = donations.donateAndPay(validCheck, new ReceiptOptions(false, false));
        check(rCheck.isSuccessful() && rCheck.getMessage().contains("12345678"),
                "Valid check details should be accepted");

        // Cash: rejects letters in phone, accepts optional blank or 8-15 digits
        DonationDetails badCash = money(donor, "50", "cash");
        badCash.setPaymentInput(PaymentInput.cash("abc-phone", "Front door"));
        check(!donations.donateAndPay(badCash, new ReceiptOptions(false, false)).isSuccessful(),
                "Cash payment with letters in contact phone must be declined");

        DonationDetails validCash = money(donor, "50", "cash");
        validCash.setPaymentInput(PaymentInput.cash("01000000002", "Collect after 5 PM"));
        check(donations.donateAndPay(validCash, new ReceiptOptions(false, false)).isSuccessful(),
                "Valid cash payment details should be accepted");
    }
}
