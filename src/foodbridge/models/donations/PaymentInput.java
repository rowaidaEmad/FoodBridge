package foodbridge.models.donations;

/**
 * Transient checkout inputs passed to DonationProcessingStrategy implementations
 * for lightweight length and character-type validation (no real card/Luhn check).
 */
public class PaymentInput {
    private String cardholderName;
    private String cardNumber;
    private String expiry;
    private String cvv;

    private String checkNumber;
    private String bankName;

    private String contactPhone;
    private String cashNote;

    public static PaymentInput online(String cardholderName, String cardNumber, String expiry, String cvv) {
        PaymentInput input = new PaymentInput();
        input.cardholderName = cardholderName;
        input.cardNumber = cardNumber;
        input.expiry = expiry;
        input.cvv = cvv;
        return input;
    }

    public static PaymentInput check(String checkNumber, String bankName) {
        PaymentInput input = new PaymentInput();
        input.checkNumber = checkNumber;
        input.bankName = bankName;
        return input;
    }

    public static PaymentInput cash(String contactPhone, String cashNote) {
        PaymentInput input = new PaymentInput();
        input.contactPhone = contactPhone;
        input.cashNote = cashNote;
        return input;
    }

    public String getCardholderName() {
        return cardholderName;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public String getExpiry() {
        return expiry;
    }

    public String getCvv() {
        return cvv;
    }

    public String getCheckNumber() {
        return checkNumber;
    }

    public String getBankName() {
        return bankName;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public String getCashNote() {
        return cashNote;
    }
}
