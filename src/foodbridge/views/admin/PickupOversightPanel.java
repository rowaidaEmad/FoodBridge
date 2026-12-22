package foodbridge.views.admin;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;

import foodbridge.controllers.PickupController;
import foodbridge.controllers.VolunteerController;
import foodbridge.models.enums.PickupTaskStatus;
import foodbridge.models.operations.PickupTask;
import foodbridge.models.users.Volunteer;
import foodbridge.views.Dialogs;
import foodbridge.views.SwingSupport;
import foodbridge.views.UITheme;

/** Admin tab listing every pickup task, with cancel and reassign. */
class PickupOversightPanel extends JPanel {
    private static final String ALL = "ALL";

    private final VolunteerController volunteerController;
    private final PickupController pickupController;
    private final JComboBox<Object> statusFilter = new JComboBox<>();
    private final JTable table =
            SwingSupport.readOnlyTable("ID", "Items", "Status", "Volunteer", "Beneficiary");

    PickupOversightPanel(VolunteerController volunteerController, PickupController pickupController) {
        super(new BorderLayout(14, 14));
        this.volunteerController = volunteerController;
        this.pickupController = pickupController;
        setBackground(UITheme.BG_APP);
        setBorder(new EmptyBorder(18, 22, 18, 22));

        statusFilter.addItem(ALL);
        for (PickupTaskStatus status : PickupTaskStatus.values()) {
            statusFilter.addItem(status);
        }
        UITheme.styleInput(statusFilter);
        statusFilter.addActionListener(e -> refresh());

        JButton reassign = UITheme.secondaryButton("Reassign");
        reassign.addActionListener(e -> SwingSupport.attempt(this, this::reassign));
        JButton cancel = UITheme.dangerButton("Cancel Task");
        cancel.addActionListener(e -> SwingSupport.attempt(this, this::cancel));

        JPanel filter = new JPanel(new FlowLayout(FlowLayout.LEFT));
        filter.setOpaque(false);
        filter.add(statusFilter);

        add(filter, BorderLayout.NORTH);
        add(UITheme.scrollPane(table), BorderLayout.CENTER);
        add(UITheme.actionBar(reassign, cancel), BorderLayout.SOUTH);
    }

    void refresh() {
        Object filter = statusFilter.getSelectedItem();
        SwingSupport.load(this, () -> rows(filter), rows -> SwingSupport.setRows(table, rows));
    }

    private List<Object[]> rows(Object filter) {
        Map<Integer, String> names = volunteerController.listVolunteers().stream()
                .collect(Collectors.toMap(Volunteer::getId, Volunteer::getName));
        List<Object[]> rows = new ArrayList<>();
        for (PickupTask task : pickupController.listAll()) {
            if (ALL.equals(filter) || task.getStatus() == filter) {
                rows.add(new Object[] { task.getId(), task.getItemsSummary(), task.getStatus(),
                        task.getVolunteer() == null ? "" : names.get(task.getVolunteer().getId()),
                        task.getBeneficiary() == null ? "" : task.getBeneficiary().getName() });
            }
        }
        return rows;
    }

    private void reassign() {
        int taskId = SwingSupport.selectedId(table);
        SwingSupport.load(this, volunteerController::listVolunteers, volunteers -> {
            JComboBox<String> choice = new JComboBox<>(
                    volunteers.stream().map(Volunteer::getName).toArray(String[]::new));
            int answer = JOptionPane.showConfirmDialog(this, choice, "Reassign to", JOptionPane.OK_CANCEL_OPTION);
            if (answer == JOptionPane.OK_OPTION && choice.getSelectedIndex() >= 0) {
                int volunteerId = volunteers.get(choice.getSelectedIndex()).getId();
                SwingSupport.run(this, () -> pickupController.reassignTask(taskId, volunteerId), this::refresh);
            }
        });
    }

    private void cancel() {
        int taskId = SwingSupport.selectedId(table);
        String reason = Dialogs.prompt(this, "Cancel Task", "Reason:", "");
        if (reason != null) {
            SwingSupport.run(this, () -> pickupController.cancelTask(taskId, reason), this::refresh);
        }
    }
}
