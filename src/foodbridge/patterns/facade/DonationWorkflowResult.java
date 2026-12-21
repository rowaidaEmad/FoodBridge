package foodbridge.patterns.facade;

/**
 * Returned by DonationWorkflowFacade.donateAndPay (helper, not a pattern role). Immutable.
 * paymentReference and receiptText are null when the payment was declined or the receipt could not be built.
 */
public class DonationWorkflowResult {
    private final int donationId;
    private final boolean successful;
    private final String paymentReference;
    private final String receiptText;
    private final String message;

    public DonationWorkflowResult(int donationId, boolean successful, String paymentReference, String receiptText,
            String message) {
        this.donationId = donationId;
        this.successful = successful;
        this.paymentReference = paymentReference;
        this.receiptText = receiptText;
        this.message = message;
    }

    public int getDonationId() {
        return donationId;
    }

    public boolean isSuccessful() {
        return successful;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public String getReceiptText() {
        return receiptText;
    }

    public String getMessage() {
        return message;
    }
}
