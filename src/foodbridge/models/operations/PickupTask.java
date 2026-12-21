package foodbridge.models.operations;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

import foodbridge.models.donations.FoodDonation;
import foodbridge.models.enums.PickupTaskStatus;
import foodbridge.models.lookups.Area;
import foodbridge.models.users.Beneficiary;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.state.PickupTaskState;

/**
 * Core domain. A Volunteer picks up a FoodDonation and delivers it to a Beneficiary.
 */
public class PickupTask {
    private static final double MINIMUM_HOURS = 0.25;

    private int id;
    private FoodDonation donation;
    private Volunteer volunteer;
    private Beneficiary beneficiary;
    private LocalDateTime pickupTime;
    private LocalDateTime deliveryTime;
    private PickupTaskStatus status = PickupTaskStatus.PENDING;
    private PickupTaskState state = PickupTaskState.of(status);
    private double hoursSpent;
    private String requiredSkill;
    private String itemsSummary;
    private Area area;

    public PickupTask() {
    }

    public boolean canBeAssigned() {
        return state.canAssign();
    }

    public void assign(Volunteer v) {
        state.assign(this, v);
    }

    public void decline() {
        state.decline(this);
    }

    public void markPickedUp() {
        state.pickUp(this);
    }

    public Distribution markDelivered() {
        state.deliver(this);
        return new Distribution(donation, beneficiary, volunteer, LocalDate.now());
    }

    public void cancel() {
        state.cancel(this);
    }

    public double calculateHours() {
        if (pickupTime == null || deliveryTime == null) {
            return 0;
        }
        return Math.max(MINIMUM_HOURS, Duration.between(pickupTime, deliveryTime).toMinutes() / 60.0);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public FoodDonation getDonation() {
        return donation;
    }

    public void setDonation(FoodDonation donation) {
        this.donation = donation;
    }

    public Volunteer getVolunteer() {
        return volunteer;
    }

    public void setVolunteer(Volunteer volunteer) {
        this.volunteer = volunteer;
    }

    public Beneficiary getBeneficiary() {
        return beneficiary;
    }

    public void setBeneficiary(Beneficiary beneficiary) {
        this.beneficiary = beneficiary;
    }

    public LocalDateTime getPickupTime() {
        return pickupTime;
    }

    public void setPickupTime(LocalDateTime pickupTime) {
        this.pickupTime = pickupTime;
    }

    public LocalDateTime getDeliveryTime() {
        return deliveryTime;
    }

    public void setDeliveryTime(LocalDateTime deliveryTime) {
        this.deliveryTime = deliveryTime;
    }

    public PickupTaskStatus getStatus() {
        return status;
    }

    public void setStatus(PickupTaskStatus status) {
        this.status = status;
        state = PickupTaskState.of(status);
    }

    public double getHoursSpent() {
        return hoursSpent;
    }

    public void setHoursSpent(double hoursSpent) {
        this.hoursSpent = hoursSpent;
    }

    public String getRequiredSkill() {
        return requiredSkill;
    }

    public void setRequiredSkill(String requiredSkill) {
        this.requiredSkill = requiredSkill;
    }

    public Area getArea() {
        return area;
    }

    public void setArea(Area area) {
        this.area = area;
    }

    public String getItemsSummary() {
        return itemsSummary;
    }

    public void setItemsSummary(String itemsSummary) {
        this.itemsSummary = itemsSummary;
    }
}
