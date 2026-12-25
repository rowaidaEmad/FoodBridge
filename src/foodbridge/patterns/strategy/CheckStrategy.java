package foodbridge.patterns.strategy;

import foodbridge.models.donations.DonationProcessingResult;
import foodbridge.models.donations.MoneyDonation;
import foodbridge.models.donations.PaymentInput;

// Strategy pattern - ConcreteStrategy
/**
 * STRATEGY - ConcreteStrategy. Paper or bank check.
 * Validates check number length/digits and bank name when PaymentInput is provided.
 */
public class CheckStrategy implements DonationProcessingStrategy {
    @Override
    public DonationProcessingResult process(MoneyDonation donation) {
        DonationProcessingResult invalid = invalid(donation);
        if (invalid != null) {
            return invalid;
        }
        PaymentInput input = donation.getPaymentInput();
        String details = "";
        if (input != null) {
            String error = validateInput(input);
            if (error != null) {
                return new DonationProcessingResult(false, null, error);
            }
            details = " (#" + input.getCheckNumber().trim() + ", " + input.getBankName().trim() + ")";
        }
        String reference = "CHK-" + donation.getId() + "-" + System.currentTimeMillis();
        return new DonationProcessingResult(true, reference, "Check" + details + " received; pending deposit");
    }

    /** Validates check number (6-12 digits) and bank name (2-60 chars). */
    public static String validateInput(PaymentInput input) {
        String checkNum = input.getCheckNumber() == null ? "" : input.getCheckNumber().trim();
        if (!checkNum.matches("\\d{6,12}")) {
            return "Check number must be 6-12 digits.";
        }
        String bank = input.getBankName() == null ? "" : input.getBankName().trim();
        if (bank.length() < 2 || bank.length() > 60 || !bank.matches("[A-Za-z0-9 .&'-]+")) {
            return "Bank name must be 2-60 letters/numbers.";
        }
        return null;
    }

    private DonationProcessingResult invalid(MoneyDonation donation) {
        if (donation == null) {
            throw new IllegalArgumentException("Donation is required");
        }
        return donation.getAmount() <= 0 ? new DonationProcessingResult(false, null, "Invalid amount") : null;
    }
}
