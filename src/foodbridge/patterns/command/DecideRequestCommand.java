package foodbridge.patterns.command;

import foodbridge.controllers.BeneficiaryController;

/** The shared session history can undo decisions, never beneficiary cancellations. */
public final class DecideRequestCommand implements Command {
    private final BeneficiaryController controller;
    private final int requestId;
    private final String decision;
    private boolean notified;

    public DecideRequestCommand(BeneficiaryController controller, int requestId, String decision) {
        this.controller = controller;
        this.requestId = requestId;
        this.decision = decision;
    }

    @Override public void execute() {
        notified = controller.updateRequestStatus(requestId, decision);
    }

    @Override public void undo() {
        notified = controller.undoRequestDecision(requestId, decision);
    }

    public boolean wasNotified() { return notified; }
    @Override public String getName() { return "DecideRequestCommand"; }
    @Override public String getDescription() {
        return "Request #" + requestId + " — " + decision + (notified ? "" : " (notification failed)");
    }
}
