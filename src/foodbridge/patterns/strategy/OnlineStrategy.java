package foodbridge.patterns.strategy;

import java.util.UUID;

import foodbridge.models.donations.DonationProcessingResult;
import foodbridge.models.donations.MoneyDonation;
import foodbridge.models.donations.PaymentInput;

// Strategy pattern - ConcreteStrategy
/**
 * STRATEGY - ConcreteStrategy. Simulated card / wallet gateway (no real payment API or Luhn check).
 * Validates basic field lengths & character types when PaymentInput is provided.
 */
public class OnlineStrategy implements DonationProcessingStrategy {
    private static final double GATEWAY_LIMIT = 100000;

    @Override
    public DonationProcessingResult process(MoneyDonation donation) {
        DonationProcessingResult invalid = invalid(donation);
        if (invalid != null) {
            return invalid;
        }
        String lastFour = null;
        PaymentInput input = donation.getPaymentInput();
        if (input != null) {
            String error = validateInput(input);
            if (error != null) {
                return new DonationProcessingResult(false, null, error);
            }
            String digits = digitsOnly(input.getCardNumber());
            lastFour = digits.substring(digits.length() - 4);
        }
        if (donation.getAmount() > GATEWAY_LIMIT) {
            return new DonationProcessingResult(false, null, "Payment declined by gateway (limit exceeded)");
        }
        String msg = lastFour == null
                ? "Online payment approved"
                : "Online payment approved (card ending in " + lastFour + ")";
        return new DonationProcessingResult(true, generateTransactionId(), msg);
    }

    /** Validates character types and lengths only (no real card/Luhn enforcement). */
    public static String validateInput(PaymentInput input) {
        String name = input.getCardholderName() == null ? "" : input.getCardholderName().trim();
        if (name.length() < 2 || name.length() > 60 || !name.matches("[A-Za-z .'-]+")) {
            return "Cardholder name must be 2-60 letters/spaces.";
        }
        String rawCard = input.getCardNumber() == null ? "" : input.getCardNumber().trim();
        if (!rawCard.matches("[0-9 -]+")) {
            return "Card number must contain digits only.";
        }
        String digits = digitsOnly(rawCard);
        if (digits.length() != 16) {
            return "Card number must be exactly 16 digits.";
        }
        String expiry = input.getExpiry() == null ? "" : input.getExpiry().trim();
        if (!expiry.matches("(0[1-9]|1[0-2])/\\d{2}")) {
            return "Expiry date must use MM/YY format (e.g. 08/28).";
        }
        String cvv = input.getCvv() == null ? "" : input.getCvv().trim();
        if (!cvv.matches("\\d{3,4}")) {
            return "CVV must be 3 or 4 digits.";
        }
        return null;
    }

    private static String digitsOnly(String value) {
        return value.replaceAll("[ -]", "");
    }

    private String generateTransactionId() {
        return "ONL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private DonationProcessingResult invalid(MoneyDonation donation) {
        if (donation == null) {
            throw new IllegalArgumentException("Donation is required");
        }
        return donation.getAmount() <= 0 ? new DonationProcessingResult(false, null, "Invalid amount") : null;
    }
}
