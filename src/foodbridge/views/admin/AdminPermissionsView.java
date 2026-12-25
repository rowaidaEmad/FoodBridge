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
import javax.swing.border.TitledBorder;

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
 * Admins with MANAGE_PERMISSIONS can switch between any admin account; limited admins view their own.
 */
public class AdminPermissionsView extends ModuleView {
    private record AdminOption(Admin admin, boolean self) {
        @Override
        public String toString() {
            return "#" + admin.getId() + " — " + admin.getName() + " (" + admin.getEmail() + ")"
                    + (self ? " [you]" : "");
        }
    }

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
    private final Admin loggedInAdmin;
    private final CommandInvoker invoker;
    private final DefaultListModel<String> permissions = new DefaultListModel<>();
    private final JList<String> list = new JList<>(permissions);
    private final JComboBox<AdminOption> targetAdminBox = new JComboBox<>();
    private final JTextField newPermission = new JTextField(22);
    private final JComboBox<PermissionPreset> presetBox = new JComboBox<>(PRESETS);
    private final JButton undoBtn;
    private final JPanel listCard;
    private boolean updatingAdmins;

    public AdminPermissionsView(AdminController adminController, Admin admin, CommandInvoker invoker) {
        super("FoodBridge - Admin permissions", 820, 620);
        this.adminController = adminController;
        this.loggedInAdmin = admin;
        this.invoker = invoker;

        UITheme.styleInput(targetAdminBox);
        UITheme.styleInput(newPermission);
        UITheme.styleInput(presetBox);
        UITheme.styleList(list);

        targetAdminBox.addActionListener(e -> {
            if (!updatingAdmins) {
                loadSelectedAdminPermissions();
            }
        });

        JPanel adminRow = new JPanel(new BorderLayout(10, 0));
        adminRow.setOpaque(false);
        JLabel adminLbl = new JLabel("Target admin");
        adminLbl.setFont(UITheme.FONT_BODY_BOLD);
        adminLbl.setForeground(UITheme.TEXT_SECONDARY);
        adminRow.add(adminLbl, BorderLayout.WEST);
        adminRow.add(targetAdminBox, BorderLayout.CENTER);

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

        JPanel topControls = new JPanel(new GridLayout(3, 1, 0, 10));
        topControls.setOpaque(false);
        topControls.add(adminRow);
        topControls.add(addRow);
        topControls.add(presetRow);

        undoBtn = ghostButton("Undo", this::undoLast);

        JPanel addCard = UITheme.titledCard("Grant Permission or Apply Preset (MacroCommand)", topControls);
        listCard = UITheme.titledCard("Assigned Permissions for " + admin.getName(), scroll(list));
        JPanel actions = UITheme.actionBar(
                ghostButton("Refresh", this::refresh),
                undoBtn,
                dangerButton("Remove selected", this::removePermission));

        content.add(addCard, BorderLayout.NORTH);
        content.add(listCard, BorderLayout.CENTER);
        content.add(actions, BorderLayout.SOUTH);
        syncHistoryButtons();
    }

    private Admin selectedAdmin() {
        AdminOption option = (AdminOption) targetAdminBox.getSelectedItem();
        return option != null ? option.admin() : loggedInAdmin;
    }

    private void updateListTitle(Admin target) {
        if (listCard.getBorder() instanceof javax.swing.border.CompoundBorder compound
                && compound.getOutsideBorder() instanceof TitledBorder tb) {
            tb.setTitle("Assigned Permissions for " + target.getName() + " (#" + target.getId() + ")");
            listCard.repaint();
        }
    }

    @Override
    protected void refresh() {
        int previousId = selectedAdmin().getId();
        task(() -> {
            List<Admin> admins = adminController.listAdmins();
            Admin target = admins.stream()
                    .filter(a -> a.getId() == previousId)
                    .findFirst()
                    .orElse(admins.isEmpty() ? loggedInAdmin : admins.get(0));
            List<String> sorted = new ArrayList<>(adminController.getPermissions(target.getId()));
            sorted.sort(null);
            return new RefreshData(admins, target, sorted);
        }, data -> {
            updatingAdmins = true;
            try {
                targetAdminBox.removeAllItems();
                AdminOption toSelect = null;
                for (Admin a : data.admins()) {
                    AdminOption opt = new AdminOption(a, a.getId() == loggedInAdmin.getId());
                    targetAdminBox.addItem(opt);
                    if (a.getId() == data.target().getId()) {
                        toSelect = opt;
                    }
                }
                if (toSelect != null) {
                    targetAdminBox.setSelectedItem(toSelect);
                }
                targetAdminBox.setEnabled(data.admins().size() > 1);
            } finally {
                updatingAdmins = false;
            }
            updateListTitle(data.target());
            permissions.clear();
            data.permissions().forEach(permissions::addElement);
            syncHistoryButtons();
        });
    }

    private void loadSelectedAdminPermissions() {
        Admin target = selectedAdmin();
        task(() -> {
            List<String> sorted = new ArrayList<>(adminController.getPermissions(target.getId()));
            sorted.sort(null);
            return sorted;
        }, found -> {
            updateListTitle(target);
            permissions.clear();
            found.forEach(permissions::addElement);
            syncHistoryButtons();
        });
    }

    private record RefreshData(List<Admin> admins, Admin target, List<String> permissions) { }

    private void addPermission() {
        Admin target = selectedAdmin();
        String text = newPermission.getText();
        task(() -> {
            invoker.execute(new GrantPermissionCommand(adminController, target.getId(), text));
            return true;
        }, ok -> {
            newPermission.setText("");
            message("Permission added to " + target.getName() + ".");
            loadSelectedAdminPermissions();
        });
    }

    private void removePermission() {
        Admin target = selectedAdmin();
        String selected = list.getSelectedValue();
        if (selected == null) {
            throw new IllegalArgumentException("Select a permission first.");
        }
        task(() -> {
            invoker.execute(new RevokePermissionCommand(adminController, target.getId(), selected));
            return true;
        }, ok -> loadSelectedAdminPermissions());
    }

    private void grantPreset() {
        Admin target = selectedAdmin();
        PermissionPreset preset = (PermissionPreset) presetBox.getSelectedItem();
        if (preset == null) {
            return;
        }
        task(() -> {
            Set<String> current = adminController.getPermissions(target.getId());
            List<Command> steps = new ArrayList<>();
            for (AdminPermission perm : preset.permissions()) {
                if (!current.contains(perm.key())) {
                    steps.add(new GrantPermissionCommand(adminController, target.getId(), perm.key()));
                }
            }
            if (steps.isEmpty()) {
                return 0;
            }
            MacroCommand macro = new MacroCommand(
                    "GrantPermissionPreset",
                    "Granted preset \"" + preset.label() + "\" (" + steps.size() + " permissions) to "
                            + target.getName() + " (#" + target.getId() + ")",
                    steps);
            invoker.execute(macro);
            return steps.size();
        }, count -> {
            message(count == 0
                    ? "All permissions in this preset are already assigned to " + target.getName() + "."
                    : "Preset applied (" + count + " permissions granted to " + target.getName() + ").");
            loadSelectedAdminPermissions();
        });
    }

    private void revokePreset() {
        Admin target = selectedAdmin();
        PermissionPreset preset = (PermissionPreset) presetBox.getSelectedItem();
        if (preset == null) {
            return;
        }
        boolean isSelf = target.getId() == loggedInAdmin.getId();
        task(() -> {
            Set<String> current = adminController.getPermissions(target.getId());
            List<Command> steps = new ArrayList<>();
            for (AdminPermission perm : preset.permissions()) {
                if (isSelf && perm == AdminPermission.MANAGE_PERMISSIONS) {
                    continue; // Avoid revoking own MANAGE_PERMISSIONS lockout
                }
                if (current.contains(perm.key())) {
                    steps.add(new RevokePermissionCommand(adminController, target.getId(), perm.key()));
                }
            }
            if (steps.isEmpty()) {
                return 0;
            }
            MacroCommand macro = new MacroCommand(
                    "RevokePermissionPreset",
                    "Revoked preset \"" + preset.label() + "\" (" + steps.size() + " permissions) from "
                            + target.getName() + " (#" + target.getId() + ")",
                    steps);
            invoker.execute(macro);
            return steps.size();
        }, count -> {
            message(count == 0
                    ? "None of the revocable permissions in this preset are currently assigned to "
                            + target.getName() + "."
                    : "Preset revoked (" + count + " permissions removed from " + target.getName() + ").");
            loadSelectedAdminPermissions();
        });
    }

    private void undoLast() {
        task(invoker::undoLast, undone -> {
            message("Undone: " + undone.getDescription());
            loadSelectedAdminPermissions();
        });
    }

    private void syncHistoryButtons() {
        String nextUndo = invoker.peekUndoDescription();
        undoBtn.setEnabled(invoker.canUndo());
        undoBtn.setToolTipText(nextUndo == null ? "Nothing to undo" : "Undo: " + nextUndo);
    }
}
