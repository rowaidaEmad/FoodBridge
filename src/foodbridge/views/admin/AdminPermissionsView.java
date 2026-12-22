package foodbridge.views.admin;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;

import foodbridge.controllers.AdminController;
import foodbridge.models.enums.AdminPermission;
import foodbridge.models.users.Admin;
import foodbridge.patterns.command.Command;
import foodbridge.patterns.command.CommandInvoker;
import foodbridge.patterns.command.GrantPermissionCommand;
import foodbridge.patterns.command.MacroCommand;
import foodbridge.patterns.command.RevokePermissionCommand;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/**
 * Admin permissions management screen; talks only to AdminController (protected by AdminServiceProxy)
 * and routes single and bulk preset (MacroCommand) grant/revoke operations through CommandInvoker.
 */
public class AdminPermissionsView extends ModuleView {
    private record PermissionPreset(String label, List<AdminPermission> permissions) {
        @Override
        public String toString() {
            return label;
        }
    }

    private static final PermissionPreset[] PRESETS = {
            new PermissionPreset("Event Lead (Events + Volunteers + Broadcasts)",
                    List.of(AdminPermission.MANAGE_EVENTS, AdminPermission.MANAGE_VOLUNTEERS,
                            AdminPermission.SEND_BROADCASTS)),
            new PermissionPreset("Operations Lead (Donations + Beneficiaries + Reports)",
                    List.of(AdminPermission.MANAGE_DONATIONS, AdminPermission.MANAGE_BENEFICIARIES,
                            AdminPermission.VIEW_REPORTS)),
            new PermissionPreset("System Admin (Users + Lookups + Permissions)",
                    List.of(AdminPermission.MANAGE_USERS, AdminPermission.MANAGE_LOOKUPS,
                            AdminPermission.MANAGE_PERMISSIONS)),
            new PermissionPreset("Full Admin (All 9 Permissions)", List.of(AdminPermission.values()))
    };

    private final AdminController adminController;
    private final Admin admin;
    private final CommandInvoker invoker;
    private final DefaultListModel<String> permissions = new DefaultListModel<>();
    private final JList<String> list = new JList<>(permissions);
    private final JTextField newPermission = new JTextField(22);
    private final JComboBox<PermissionPreset> presetBox = new JComboBox<>(PRESETS);
    private final JButton undoBtn;

    public AdminPermissionsView(AdminController adminController, Admin admin, CommandInvoker invoker) {
        super("FoodBridge - My permissions", 780, 580);
        this.adminController = adminController;
        this.admin = admin;
        this.invoker = invoker;

        UITheme.styleInput(newPermission);
        UITheme.styleInput(presetBox);
        UITheme.styleList(list);

        JPanel addRow = new JPanel(new BorderLayout(10, 0));
        addRow.setOpaque(false);
        JLabel lbl = new JLabel("Permission name");
        lbl.setFont(UITheme.FONT_BODY_BOLD);
        lbl.setForeground(UITheme.TEXT_SECONDARY);
        addRow.add(lbl, BorderLayout.WEST);
        addRow.add(newPermission, BorderLayout.CENTER);
        addRow.add(primaryButton("Add", this::addPermission), BorderLayout.EAST);

        JPanel presetRow = new JPanel(new BorderLayout(10, 0));
        presetRow.setOpaque(false);
        JLabel presetLbl = new JLabel("Role preset");
        presetLbl.setFont(UITheme.FONT_BODY_BOLD);
        presetLbl.setForeground(UITheme.TEXT_SECONDARY);
        JPanel presetButtons = new JPanel(new GridLayout(1, 2, 8, 0));
        presetButtons.setOpaque(false);
        presetButtons.add(button("Grant preset", this::grantPreset));
        presetButtons.add(dangerButton("Revoke preset", this::revokePreset));
        presetRow.add(presetLbl, BorderLayout.WEST);
        presetRow.add(presetBox, BorderLayout.CENTER);
        presetRow.add(presetButtons, BorderLayout.EAST);

        JPanel topControls = new JPanel(new GridLayout(2, 1, 0, 10));
        topControls.setOpaque(false);
        topControls.add(addRow);
        topControls.add(presetRow);

        undoBtn = ghostButton("Undo", this::undoLast);

        JPanel addCard = UITheme.titledCard("Grant Permission or Apply Preset (MacroCommand)", topControls);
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

    private void grantPreset() {
        PermissionPreset preset = (PermissionPreset) presetBox.getSelectedItem();
        if (preset == null) {
            return;
        }
        task(() -> {
            Set<String> current = adminController.getPermissions(admin.getId());
            List<Command> steps = new ArrayList<>();
            for (AdminPermission perm : preset.permissions()) {
                if (!current.contains(perm.key())) {
                    steps.add(new GrantPermissionCommand(adminController, admin.getId(), perm.key()));
                }
            }
            if (steps.isEmpty()) {
                return 0;
            }
            MacroCommand macro = new MacroCommand(
                    "GrantPermissionPreset",
                    "Granted preset \"" + preset.label() + "\" (" + steps.size() + " permissions) to admin #" + admin.getId(),
                    steps);
            invoker.execute(macro);
            return steps.size();
        }, count -> {
            message(count == 0
                    ? "All permissions in this preset are already assigned."
                    : "Preset applied (" + count + " permissions granted in one MacroCommand).");
            refresh();
        });
    }

    private void revokePreset() {
        PermissionPreset preset = (PermissionPreset) presetBox.getSelectedItem();
        if (preset == null) {
            return;
        }
        task(() -> {
            Set<String> current = adminController.getPermissions(admin.getId());
            List<Command> steps = new ArrayList<>();
            for (AdminPermission perm : preset.permissions()) {
                if (perm == AdminPermission.MANAGE_PERMISSIONS) {
                    continue; // Avoid revoking own MANAGE_PERMISSIONS lockout
                }
                if (current.contains(perm.key())) {
                    steps.add(new RevokePermissionCommand(adminController, admin.getId(), perm.key()));
                }
            }
            if (steps.isEmpty()) {
                return 0;
            }
            MacroCommand macro = new MacroCommand(
                    "RevokePermissionPreset",
                    "Revoked preset \"" + preset.label() + "\" (" + steps.size() + " permissions) from admin #" + admin.getId(),
                    steps);
            invoker.execute(macro);
            return steps.size();
        }, count -> {
            message(count == 0
                    ? "None of the revocable permissions in this preset are currently assigned."
                    : "Preset revoked (" + count + " permissions removed in one MacroCommand).");
            refresh();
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
