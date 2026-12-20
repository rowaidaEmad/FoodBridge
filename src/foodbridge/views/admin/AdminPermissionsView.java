package foodbridge.views.admin;

import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;

import javax.swing.DefaultListModel;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;

import foodbridge.controllers.AdminController;
import foodbridge.models.users.Admin;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/**
 * Admin permissions management screen; talks only to AdminController (protected by AdminServiceProxy).
 */
public class AdminPermissionsView extends ModuleView {
    private final AdminController adminController;
    private final Admin admin;
    private final DefaultListModel<String> permissions = new DefaultListModel<>();
    private final JList<String> list = new JList<>(permissions);
    private final JTextField newPermission = new JTextField(22);

    public AdminPermissionsView(AdminController adminController, Admin admin) {
        super("FoodBridge - My permissions", 680, 500);
        this.adminController = adminController;
        this.admin = admin;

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

        JPanel addCard = UITheme.titledCard("Grant Permission (e.g. MANAGE_EVENTS, MANAGE_USERS)", addRow);
        JPanel listCard = UITheme.titledCard("Assigned Permissions for " + admin.getName(), scroll(list));
        JPanel actions = UITheme.actionBar(
                ghostButton("Refresh", this::refresh),
                dangerButton("Remove selected", this::removePermission));

        content.add(addCard, BorderLayout.NORTH);
        content.add(listCard, BorderLayout.CENTER);
        content.add(actions, BorderLayout.SOUTH);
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
        });
    }

    private void addPermission() {
        String text = newPermission.getText();
        task(() -> adminController.addPermission(admin.getId(), text), added -> {
            newPermission.setText("");
            message(added ? "Permission added." : "You already have this permission.");
            refresh();
        });
    }

    private void removePermission() {
        String selected = list.getSelectedValue();
        if (selected == null) {
            throw new IllegalArgumentException("Select a permission first.");
        }
        task(() -> adminController.removePermission(admin.getId(), selected), removed -> refresh());
    }
}
