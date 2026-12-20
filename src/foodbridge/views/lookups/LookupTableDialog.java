package foodbridge.views.lookups;

import java.awt.BorderLayout;
import java.awt.Dialog;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import foodbridge.views.BackBar;
import foodbridge.views.Dialogs;
import foodbridge.views.UITheme;
import foodbridge.views.WindowManager;

/**
 * Shared modern modal dialog for id/name lookup tables (Donation statuses, Event types, Food categories, Units).
 */
class LookupTableDialog {
    private final JDialog dialog;
    private final DefaultTableModel model = new DefaultTableModel(new Object[] { "ID", "Name" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);
    private final String itemName;
    private final Supplier<List<Object[]>> rows;

    LookupTableDialog(String title, String itemName, Supplier<List<Object[]>> rows, Consumer<String> add,
            BiConsumer<Integer, String> rename, IntConsumer delete) {
        UITheme.install();
        this.itemName = itemName;
        this.rows = rows;
        this.dialog = new JDialog(WindowManager.getMainWindow(), "FoodBridge - " + title,
                Dialog.ModalityType.APPLICATION_MODAL);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UITheme.styleTable(table);
        table.getColumnModel().getColumn(0).setMaxWidth(64);

        JButton addButton = UITheme.primaryButton("Add");
        JButton renameButton = UITheme.secondaryButton("Rename");
        JButton deleteButton = UITheme.dangerButton("Delete");

        addButton.addActionListener(e -> {
            String name = Dialogs.prompt(dialog, "Add " + itemName, "New " + itemName + " name:", "");
            if (name != null) {
                run(() -> add.accept(name));
            }
        });
        renameButton.addActionListener(e -> {
            int row = selectedRow();
            if (row >= 0) {
                String name = Dialogs.prompt(dialog, "Rename " + itemName, "New name:",
                        String.valueOf(model.getValueAt(row, 1)));
                if (name != null) {
                    run(() -> rename.accept((Integer) model.getValueAt(row, 0), name));
                }
            }
        });
        deleteButton.addActionListener(e -> {
            int row = selectedRow();
            if (row >= 0 && Dialogs.confirm(dialog, "Delete " + itemName,
                    "Delete '" + model.getValueAt(row, 1) + "'?", "Delete", true)) {
                run(() -> delete.accept((Integer) model.getValueAt(row, 0)));
            }
        });

        JPanel body = new JPanel(new BorderLayout(14, 14));
        body.setBackground(UITheme.BG_APP);
        body.setBorder(new EmptyBorder(16, 20, 16, 20));
        body.add(UITheme.titledCard(title, UITheme.scrollPane(table)), BorderLayout.CENTER);
        body.add(UITheme.actionBar(deleteButton, renameButton, addButton), BorderLayout.SOUTH);

        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(UITheme.BG_APP);
        content.add(BackBar.create(dialog::dispose, title), BorderLayout.NORTH);
        content.add(body, BorderLayout.CENTER);

        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setContentPane(content);
        WindowManager.positionWindow(dialog, 580, 480, 460, 380);
    }

    void show() {
        if (reload()) {
            dialog.setVisible(true);
        }
    }

    private boolean reload() {
        try {
            model.setRowCount(0);
            for (Object[] row : rows.get()) {
                model.addRow(row);
            }
            return true;
        } catch (RuntimeException ex) {
            Dialogs.error(dialog, ex);
            return false;
        }
    }

    private int selectedRow() {
        int row = table.getSelectedRow();
        if (row < 0) {
            Dialogs.info(dialog, "Selection Required", "Select a " + itemName + " first.");
        }
        return row;
    }

    private void run(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            Dialogs.error(dialog, ex);
        }
        reload();
    }
}
