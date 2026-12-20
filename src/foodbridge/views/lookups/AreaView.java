package foodbridge.views.lookups;

import java.awt.BorderLayout;
import java.util.List;

import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

import foodbridge.controllers.LookupController;
import foodbridge.models.lookups.Area;
import foodbridge.views.Dialogs;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/**
 * Admin CRUD on areas (city and district); talks only to LookupController.
 */
public class AreaView extends ModuleView {
    private final LookupController lookupController;
    private final DefaultTableModel rows = tableModel("ID", "City", "District");
    private final JTable table = table(rows);
    private final JTextField city = new JTextField();
    private final JTextField district = new JTextField();

    public AreaView(LookupController lookupController) {
        super("FoodBridge - Areas", 720, 560);
        this.lookupController = lookupController;

        JPanel form = form();
        field(form, "City", city);
        field(form, "District", district);

        JPanel actions = UITheme.actionBar(
                dangerButton("Delete", this::delete),
                button("Save changes", this::saveChanges),
                primaryButton("Add", this::add));

        JPanel bottomCard = UITheme.titledCard("Area Details", form);
        bottomCard.add(actions, BorderLayout.SOUTH);

        content.add(UITheme.titledCard("Areas", scroll(table)), BorderLayout.CENTER);
        content.add(bottomCard, BorderLayout.SOUTH);

        table.getSelectionModel().addListSelectionListener(e -> {
            int row = table.getSelectedRow();
            if (row >= 0) {
                int modelRow = table.convertRowIndexToModel(row);
                city.setText(String.valueOf(rows.getValueAt(modelRow, 1)));
                district.setText(String.valueOf(rows.getValueAt(modelRow, 2)));
            }
        });
    }

    @Override
    protected void refresh() {
        task(lookupController::listAreas, this::showAreas);
    }

    private void showAreas(List<Area> areas) {
        rows.setRowCount(0);
        for (Area a : areas) {
            rows.addRow(new Object[] { a.getId(), a.getCity(), a.getDistrict() });
        }
    }

    private int selectedId() {
        int row = table.getSelectedRow();
        if (row < 0) {
            throw new IllegalArgumentException("Select an area first.");
        }
        return (Integer) rows.getValueAt(table.convertRowIndexToModel(row), 0);
    }

    private void add() {
        Area area = new Area(0, city.getText(), district.getText());
        task(() -> {
            lookupController.addArea(area);
            return lookupController.listAreas();
        }, list -> {
            showAreas(list);
            city.setText("");
            district.setText("");
        });
    }

    private void saveChanges() {
        Area area = new Area(selectedId(), city.getText(), district.getText());
        task(() -> {
            lookupController.updateArea(area);
            return lookupController.listAreas();
        }, this::showAreas);
    }

    private void delete() {
        int id = selectedId();
        if (!Dialogs.confirm(frame, "Delete Area", "Delete this area?", "Delete", true)) {
            return;
        }
        task(() -> {
            lookupController.deleteArea(id);
            return lookupController.listAreas();
        }, this::showAreas);
    }
}
