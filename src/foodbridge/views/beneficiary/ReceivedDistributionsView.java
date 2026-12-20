package foodbridge.views.beneficiary;

import java.awt.BorderLayout;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.table.DefaultTableModel;

import foodbridge.controllers.BeneficiaryController;
import foodbridge.models.operations.Distribution;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/** Read-only delivery history, scoped by the controller to the current beneficiary. */
public class ReceivedDistributionsView extends ModuleView {
    private final BeneficiaryController controller;
    private final DefaultTableModel rows = tableModel("ID", "Date", "Food donation ID", "Recorded quantity", "Volunteer");

    public ReceivedDistributionsView(BeneficiaryController controller) {
        super("FoodBridge - Received distributions", 900, 520);
        this.controller = controller;

        JLabel note = new JLabel("Recorded delivery quantities follow the donation record; item-level allocation is not tracked.");
        note.setFont(UITheme.FONT_SMALL);
        note.setForeground(UITheme.TEXT_MUTED);

        JPanel card = UITheme.titledCard("Deliveries Received", scroll(table(rows)));
        card.add(note, BorderLayout.SOUTH);

        content.add(card, BorderLayout.CENTER);
        content.add(UITheme.actionBar(ghostButton("Refresh", this::refresh)), BorderLayout.SOUTH);
    }

    @Override
    protected void refresh() {
        task(controller::listMyDistributions, list -> {
            rows.setRowCount(0);
            for (Distribution d : list) {
                rows.addRow(new Object[] { d.getId(), d.getDate(), d.getDonation().getId(), d.getQuantity(),
                        d.getVolunteer() == null ? "Not recorded" : d.getVolunteer().getName() });
            }
        });
    }
}
