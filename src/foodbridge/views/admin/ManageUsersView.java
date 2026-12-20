package foodbridge.views.admin;

import java.awt.BorderLayout;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

import foodbridge.controllers.UserController;
import foodbridge.models.users.User;
import foodbridge.patterns.command.CommandInvoker;
import foodbridge.patterns.command.ToggleUserActiveCommand;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/**
 * Admin user management screen; talks only to UserController and executes account status
 * toggles through CommandInvoker for Undo and audit logging.
 */
public class ManageUsersView extends ModuleView {
    private final UserController userController;
    private final CommandInvoker invoker;
    private final int currentUserId;
    private final DefaultTableModel rows = tableModel("ID", "Name", "Email", "Role", "Phone", "Address", "Active");
    private final JTable table = table(rows);
    private final JTextField email = new JTextField();
    private final JTextField phone = new JTextField();
    private final JTextField address = new JTextField();
    private final JButton undoBtn;

    public ManageUsersView(UserController userController, int currentUserId, CommandInvoker invoker) {
        super("FoodBridge - Manage users", 1040, 640);
        this.userController = userController;
        this.currentUserId = currentUserId;
        this.invoker = invoker;

        JPanel form = form();
        field(form, "Email", email);
        field(form, "Phone", phone);
        field(form, "Address", address);

        undoBtn = ghostButton("Undo", this::undoLast);

        JPanel actions = UITheme.actionBar(
                ghostButton("Refresh", this::refresh),
                undoBtn,
                dangerButton("Activate / deactivate", this::toggleActive),
                primaryButton("Save details", this::saveDetails));

        JPanel bottomCard = UITheme.titledCard("Edit Selected Account", form);
        bottomCard.add(actions, BorderLayout.SOUTH);

        content.add(UITheme.titledCard("All Accounts", scroll(table)), BorderLayout.CENTER);
        content.add(bottomCard, BorderLayout.SOUTH);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                fillForm();
            }
        });
        syncHistoryButtons();
    }

    @Override
    protected void refresh() {
        task(userController::listUsers, list -> {
            showUsers(list);
            syncHistoryButtons();
        });
    }

    private void showUsers(List<User> users) {
        rows.setRowCount(0);
        for (User u : users) {
            rows.addRow(new Object[] { u.getId(), u.getName(), u.getEmail(), u.getClass().getSimpleName(),
                    u.getPhone(), u.getAddress(), u.isActive() ? "Yes" : "No" });
        }
    }

    private void fillForm() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return;
        }
        int modelRow = table.convertRowIndexToModel(row);
        email.setText(String.valueOf(rows.getValueAt(modelRow, 2)));
        phone.setText(rows.getValueAt(modelRow, 4) == null ? "" : String.valueOf(rows.getValueAt(modelRow, 4)));
        address.setText(rows.getValueAt(modelRow, 5) == null ? "" : String.valueOf(rows.getValueAt(modelRow, 5)));
    }

    private int selectedRow() {
        int row = table.getSelectedRow();
        if (row < 0) {
            throw new IllegalArgumentException("Select a user first.");
        }
        return table.convertRowIndexToModel(row);
    }

    private void saveDetails() {
        int id = (Integer) rows.getValueAt(selectedRow(), 0);
        String newEmail = email.getText().trim();
        String newPhone = phone.getText().trim();
        String newAddress = address.getText().trim();
        task(() -> {
            userController.changeEmail(id, newEmail);
            userController.updateContactInfo(id, newPhone, newAddress);
            return userController.listUsers();
        }, list -> {
            showUsers(list);
            message("Account details saved.");
        });
    }

    private void toggleActive() {
        int row = selectedRow();
        int id = (Integer) rows.getValueAt(row, 0);
        if (id == currentUserId) {
            throw new IllegalArgumentException("You cannot deactivate your own account.");
        }
        boolean active = "No".equals(rows.getValueAt(row, 6));
        task(() -> {
            invoker.execute(new ToggleUserActiveCommand(userController, id, active));
            return userController.listUsers();
        }, list -> {
            showUsers(list);
            syncHistoryButtons();
        });
    }

    private void undoLast() {
        task(invoker::undoLast, undone -> {
            message("Undone: " + undone.getDescription());
            refresh();
        });
    }

    private void syncHistoryButtons() {
        String nextUndo = invoker.peekUndoDescription();
        undoBtn.setEnabled(invoker.canUndo());
        undoBtn.setToolTipText(nextUndo == null ? "Nothing to undo" : "Undo: " + nextUndo);
    }
}
