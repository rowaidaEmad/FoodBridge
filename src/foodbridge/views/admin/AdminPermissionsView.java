package foodbridge.views.admin;

import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;

import foodbridge.controllers.AdminController;
import foodbridge.models.users.Admin;
import foodbridge.patterns.command.CommandInvoker;
import foodbridge.patterns.command.GrantPermissionCommand;
import foodbridge.patterns.command.RevokePermissionCommand;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/**
 * Admin permissions management screen; talks only to AdminController (protected by AdminServiceProxy)
 * and routes grant/revoke operations through CommandInvoker.
 */
public class AdminPermissionsView extends ModuleView {
    private final AdminController adminController;
    private final Admin admin;
    private final CommandInvoker invoker;
    private final DefaultListModel<String> permissions = new DefaultListModel<>();
    private final JList<String> list = new JList<>(permissions);
    private final JTextField newPermission = new JTextField(22);
    private final JButton undoBtn;

    public AdminPermissionsView(AdminController adminController, Admin admin, CommandInvoker invoker) {
        super("FoodBridge - My permissions", 720, 520);
        this.adminController = adminController;
        this.admin = admin;
        this.invoker = invoker;

        UITheme.styleInput(newPermission);
        UITheme.styleList(list);

        JPanel addRow = new JPanel(new BorderLayout(10, 0));
        addRow.setOpaque(false);
        JLabel lbl = new JLabel("Permission name");
        lbl.setFont(UITheme.FONT_BODY_BOLD);
        lbl.setForeground(UITheme.TEXT_SECONDARY);
        addRow.add(lbl, BorderLayout.WEST);
        addRow.add(newPermission, BorderLayout.CENTER);
        addRow.add(primaryButton("Add", this::addPermission), BorderLayout.EAST);

        undoBtn = ghostButton("Undo", this::undoLast);

        JPanel addCard = UITheme.titledCard("Grant Permission (e.g. MANAGE_EVENTS, MANAGE_USERS)", addRow);
        JPanel listCard = UITheme.titledCard("Assigned Permissions for " + admin.getName(), scroll(list));
        JPanel actions = UITheme.actionBar(
                ghostButton("Refresh", this::refresh),
                undoBtn,
                dangerButton("Remove selected", this::removePermission));

        content.add(addCard, BorderLayout.NORTH);
        content.add(listCard, BorderLayout.CENTER);
        content.add(actions, BorderLayout.SOUTH);
        syncHistoryButtons();
    }

    @Override
    protected void refresh() {
        task(() -> {
            List<String> sorted = new ArrayList<>(adminController.getPermissions(admin.getId()));
            sorted.sort(null);
            return sorted;
        }, found -> {
            permissions.clear();
            found.forEach(permissions::addElement);
            syncHistoryButtons();
        });
    }

    private void addPermission() {
        String text = newPermission.getText();
        task(() -> {
            invoker.execute(new GrantPermissionCommand(adminController, admin.getId(), text));
            return true;
        }, ok -> {
            newPermission.setText("");
            message("Permission added.");
            refresh();
        });
    }

    private void removePermission() {
        String selected = list.getSelectedValue();
        if (selected == null) {
            throw new IllegalArgumentException("Select a permission first.");
        }
        task(() -> {
            invoker.execute(new RevokePermissionCommand(adminController, admin.getId(), selected));
            return true;
        }, ok -> refresh());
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
