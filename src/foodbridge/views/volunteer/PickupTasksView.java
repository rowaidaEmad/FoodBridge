package foodbridge.views.volunteer;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.List;
import java.util.function.IntConsumer;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;

import foodbridge.controllers.PickupController;
import foodbridge.models.lookups.Area;
import foodbridge.models.operations.PickupTask;
import foodbridge.views.BackBar;
import foodbridge.views.Dialogs;
import foodbridge.views.SwingSupport;
import foodbridge.views.UITheme;
import foodbridge.views.View;
import foodbridge.views.WindowManager;

/**
 * Volunteer pickup tasks screen; talks only to PickupController.
 */
public class PickupTasksView implements View {
    private static final String ALL_AREAS = "All areas";

    private final int volunteerId;
    private final PickupController pickupController;
    private final JFrame frame = new JFrame("FoodBridge - Pickup Tasks");
    private final JTable availableTable =
            SwingSupport.readOnlyTable("ID", "Items", "Area", "Pickup window", "Required skill", "Beneficiary");
    private final JComboBox<Object> areaFilter = new JComboBox<>();
    private final JTable myTasksTable =
            SwingSupport.readOnlyTable("ID", "Items", "Status", "Hours", "Beneficiary");

    public PickupTasksView(int volunteerId, PickupController pickupController) {
        UITheme.install();
        this.volunteerId = volunteerId;
        this.pickupController = pickupController;

        UITheme.styleInput(areaFilter);
        areaFilter.addItem(ALL_AREAS);
        pickupController.listAreas().forEach(areaFilter::addItem);
        Area home = pickupController.volunteerArea(volunteerId);
        if (home != null) {
            for (int i = 0; i < areaFilter.getItemCount(); i++) {
                if (areaFilter.getItemAt(i) instanceof Area a && a.getId() == home.getId()) {
                    areaFilter.setSelectedIndex(i);
                }
            }
        }
        areaFilter.addActionListener(e -> SwingSupport.attempt(frame, this::refresh));

        JPanel content = new JPanel(new GridLayout(2, 1, 14, 14));
        content.setBackground(UITheme.BG_APP);
        content.setBorder(new EmptyBorder(18, 22, 18, 22));
        content.add(section("Available Tasks", availableTable, availableActions()));
        content.add(section("My Tasks", myTasksTable, myTaskActions()));

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UITheme.BG_APP);
        root.add(BackBar.create(frame::dispose, "Pickup Tasks"), BorderLayout.NORTH);
        root.add(content, BorderLayout.CENTER);

        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(root);
        WindowManager.positionWindow(frame, 1000, 680, 800, 540);
    }

    @Override
    public void show() {
        SwingSupport.attempt(frame, () -> {
            refresh();
            WindowManager.bringToFront(frame);
        });
    }

    private JPanel section(String title, JTable table, JPanel actions) {
        JPanel card = UITheme.titledCard(title, UITheme.scrollPane(table));
        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    private JPanel availableActions() {
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);
        JLabel areaLbl = new JLabel("Area filter:");
        areaLbl.setFont(UITheme.FONT_BODY_BOLD);
        areaLbl.setForeground(UITheme.TEXT_SECONDARY);
        actions.add(areaLbl);
        actions.add(areaFilter);
        actions.add(actionButton(UITheme.primaryButton("Accept"), availableTable, this::accept));
        return actions;
    }

    private JPanel myTaskActions() {
        return UITheme.actionBar(
                actionButton(UITheme.dangerButton("Decline"), myTasksTable, id -> pickupController.declineTask(id, volunteerId)),
                actionButton(UITheme.secondaryButton("Picked Up"), myTasksTable, id -> pickupController.markPickedUp(id, volunteerId)),
                actionButton(UITheme.primaryButton("Delivered"), myTasksTable, id -> pickupController.markDelivered(id, volunteerId)));
    }

    private JButton actionButton(JButton button, JTable table, IntConsumer action) {
        button.addActionListener(e -> SwingSupport.attempt(frame, () -> {
            action.accept(SwingSupport.selectedId(table));
            refresh();
        }));
        return button;
    }

    private void accept(int taskId) {
        if (!pickupController.acceptTask(taskId, volunteerId)) {
            Dialogs.info(frame, "Task Unavailable", "This task was already taken by another volunteer.");
        }
    }

    private void refresh() {
        SwingSupport.setRows(availableTable, availableRows());
        SwingSupport.setRows(myTasksTable, myTaskRows());
    }

    private List<Object[]> availableRows() {
        return pickupController.listAvailable(volunteerId, selectedAreaId()).stream()
                .map(task -> new Object[] { task.getId(), task.getItemsSummary(),
                        task.getArea() == null ? "" : task.getArea().toString(), task.getDonation().getPickupWindow(),
                        SwingSupport.orEmpty(task.getRequiredSkill()), beneficiaryName(task) })
                .toList();
    }

    private List<Object[]> myTaskRows() {
        return pickupController.listMine(volunteerId).stream()
                .map(task -> new Object[] { task.getId(), task.getItemsSummary(), task.getStatus(),
                        String.format("%.2f", task.getHoursSpent()), beneficiaryName(task) })
                .toList();
    }

    private Integer selectedAreaId() {
        return areaFilter.getSelectedItem() instanceof Area area ? area.getId() : null;
    }

    private String beneficiaryName(PickupTask task) {
        return task.getBeneficiary() == null ? "" : task.getBeneficiary().getName();
    }
}
