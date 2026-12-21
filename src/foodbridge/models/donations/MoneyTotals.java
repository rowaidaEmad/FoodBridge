package foodbridge.models.donations;

import java.util.List;

import foodbridge.models.lookups.DonationStatus;

/**
 * Helper (not drawn in the diagram): adds up money donations. A paid money donation counts as paid; a Posted
 * money donation that is not paid yet counts as awaiting payment. Cancelled and Expired donations and food
 * donations are not counted. Used by the admin donations screen and the donor's "My donations".
 */
public final class MoneyTotals {
    private final double paid;
    private final int paidCount;
    private final double awaiting;
    private final int awaitingCount;

    private MoneyTotals(double paid, int paidCount, double awaiting, int awaitingCount) {
        this.paid = paid;
        this.paidCount = paidCount;
        this.awaiting = awaiting;
        this.awaitingCount = awaitingCount;
    }

    public static MoneyTotals of(List<? extends Donation> donations) {
        double paid = 0;
        double awaiting = 0;
        int paidCount = 0;
        int awaitingCount = 0;
        for (Donation d : donations) {
            if (!(d instanceof MoneyDonation m) || d.getStatus() == null) {
                continue;
            }
            if (m.isPaid()) {
                paid += m.getAmount();
                paidCount++;
            } else if (DonationStatus.POSTED.equals(d.getStatus().getName())) {
                awaiting += m.getAmount();
                awaitingCount++;
            }
        }
        return new MoneyTotals(paid, paidCount, awaiting, awaitingCount);
    }

    public double getPaid() {
        return paid;
    }

    public int getPaidCount() {
        return paidCount;
    }

    public double getAwaiting() {
        return awaiting;
    }

    public int getAwaitingCount() {
        return awaitingCount;
    }

    public boolean isEmpty() {
        return paidCount == 0 && awaitingCount == 0;
    }

    /** e.g. "Total given: 150.50 (2 paid donations)     Awaiting payment: 20.00 (1 posted donation)". */
    public String format(String paidLabel) {
        return String.format("%s: %,.2f (%d paid donation%s)     Awaiting payment: %,.2f (%d posted donation%s)",
                paidLabel, paid, paidCount, paidCount == 1 ? "" : "s", awaiting, awaitingCount,
                awaitingCount == 1 ? "" : "s");
    }
}
