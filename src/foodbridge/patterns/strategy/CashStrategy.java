package foodbridge.patterns.strategy;

import foodbridge.models.donations.DonationProcessingResult;
import foodbridge.models.donations.MoneyDonation;
import foodbridge.models.donations.PaymentInput;

// Strategy pattern - ConcreteStrategy
/**
 * STRATEGY - ConcreteStrategy. Cash collected by a volunteer at pickup.
 * Validates optional phone digits and note length when PaymentInput is provided.
 */
public class CashStrategy implements DonationProcessingStrategy {
    @Override
    public DonationProcessingResult process(MoneyDonation donation) {
        DonationProcessingResult invalid = invalid(donation);
        if (invalid != null) {
            return invalid;
        }
        PaymentInput input = donation.getPaymentInput();
        if (input != null) {
            String error = validateInput(input);
            if (error != null) {
                return new DonationProcessingResult(false, null, error);
            }
        }
        String reference = "CASH-" + donation.getId() + "-" + System.currentTimeMillis();
        return new DonationProcessingResult(true, reference, "Cash payment recorded; collected at pickup");
    }

    /** Validates optional contact phone (8-15 digits) and optional note (max 120 chars). */
    public static String validateInput(PaymentInput input) {
        String phone = input.getContactPhone() == null ? "" : input.getContactPhone().trim();
        if (!phone.isEmpty()) {
            if (!phone.matches("[+]?[0-9 -]+")) {
                return "Contact phone must contain digits only.";
            }
            String digits = phone.replaceAll("[+ -]", "");
            if (digits.length() < 8 || digits.length() > 15) {
                return "Contact phone must be 8-15 digits.";
            }
        }
        String note = input.getCashNote() == null ? "" : input.getCashNote().trim();
        if (note.length() > 120) {
            return "Cash pickup note must be 120 characters or fewer.";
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
