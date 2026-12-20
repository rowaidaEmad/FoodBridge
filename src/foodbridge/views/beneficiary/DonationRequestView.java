package foodbridge.views.beneficiary;

import java.awt.BorderLayout;
import java.math.BigDecimal;
import java.util.List;

import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JOptionPane;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

import foodbridge.controllers.BeneficiaryController;
import foodbridge.models.lookups.FoodCategory;
import foodbridge.models.lookups.Unit;
import foodbridge.models.operations.DonationRequest;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/** Submit food requests and display the logged-in beneficiary's request history. */
public class DonationRequestView extends ModuleView {
    private final BeneficiaryController controller;
    private final JComboBox<FoodCategory> category = new JComboBox<>();
    private final JComboBox<Unit> unit = new JComboBox<>();
    private final JTextField quantity = new JTextField();
    private final DefaultTableModel rows = tableModel("ID", "Date", "Category", "Quantity", "Unit", "Status");

    private final JTable history = table(rows);

    private record Data(List<FoodCategory> categories, List<Unit> units, List<DonationRequest> requests) { }

    public DonationRequestView(BeneficiaryController controller) {
        super("FoodBridge - My donation requests", 920, 680);
        this.controller = controller;

        JPanel form = form();
        field(form, "Food category", category);
        field(form, "Quantity", quantity);
        field(form, "Unit", unit);

        JPanel formCard = UITheme.titledCard("New Food Request", form);
        formCard.add(UITheme.actionBar(
                ghostButton("Refresh", this::refresh),
                primaryButton("Submit request", this::submit)), BorderLayout.SOUTH);

        content.add(formCard, BorderLayout.NORTH);
        content.add(UITheme.titledCard("Request History", scroll(history)), BorderLayout.CENTER);
        content.add(UITheme.actionBar(dangerButton("Cancel selected request", this::cancel)), BorderLayout.SOUTH);
    }

    private void cancel() {
        int row = history.getSelectedRow();
        if (row < 0 || !"PENDING".equals(history.getValueAt(row, 5))) {
            throw new IllegalArgumentException("Select a pending request to cancel.");
        }
        int id = (int) history.getValueAt(row, 0);
        if (JOptionPane.showConfirmDialog(frame, "Cancel request #" + id + "? This cannot be undone.",
                "Cancel request", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        task(() -> {
            controller.cancelOwnRequest(id);
            return true;
        }, saved -> refresh());
    }

    @Override
    protected void refresh() {
        task(() -> new Data(controller.listCategories(), controller.listUnits(), controller.listMyRequests()), data -> {
            choices(category, data.categories());
            choices(unit, data.units());
            rows.setRowCount(0);
            for (DonationRequest r : data.requests()) {
                rows.addRow(new Object[] { r.getId(), r.getDate(), r.getCategory().getName(),
                        r.getQuantity(), r.getUnit().getName(), r.getStatus() });
            }
        });
    }

    private void submit() {
        FoodCategory selectedCategory = (FoodCategory) category.getSelectedItem();
        Unit selectedUnit = (Unit) unit.getSelectedItem();
        if (selectedCategory == null || selectedUnit == null) {
            throw new IllegalArgumentException(
                    "No categories or units are available. Ask an admin to load lookup data, then refresh.");
        }
        BigDecimal amount = new BigDecimal(quantity.getText().trim());
        task(() -> {
            DonationRequest request = new DonationRequest();
            request.setCategory(selectedCategory);
            request.setUnit(selectedUnit);
            request.setQuantity(amount);
            controller.submitRequest(request);
            return true;
        }, saved -> {
            quantity.setText("");
            message("Request submitted.");
            refresh();
        });
    }
}
