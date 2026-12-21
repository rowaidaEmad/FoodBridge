package foodbridge.views.admin;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;

import foodbridge.controllers.EventController;
import foodbridge.controllers.PickupController;
import foodbridge.controllers.VolunteerController;
import foodbridge.models.operations.EventRegistration;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.command.AnnounceEventCommand;
import foodbridge.patterns.command.AssignVolunteerCommand;
import foodbridge.patterns.command.Command;
import foodbridge.patterns.command.CommandInvoker;
import foodbridge.patterns.command.MarkAttendanceCommand;
import foodbridge.views.BackBar;
import foodbridge.views.Dialogs;
import foodbridge.views.SwingSupport;
import foodbridge.views.UITheme;
import foodbridge.views.View;
import foodbridge.views.WindowManager;

/**
 * Admin screen. Ranks volunteers for a task or event, assigns them, and manages event attendance.
 */
public class VolunteerAssignmentView implements View {
    private record Target(int id, String label, boolean isEvent) {
        @Override
        public String toString() {
            return label;
        }
    }

    private final VolunteerController volunteerController;
    private final PickupController pickupController;
    private final EventController eventController;
    private final CommandInvoker invoker;
    private final JFrame frame = new JFrame("FoodBridge - Assign Volunteers");
    private final JComboBox<Target> targetBox = new JComboBox<>();
    private final JComboBox<String> strategyBox = new JComboBox<>();
    private final JTable rankedTable = SwingSupport.readOnlyTable(
            "ID", "Rank", "Name", "Availability", "Transport", "Skills", "Preferences");
    private final JTable registrationsTable = SwingSupport.readOnlyTable("ID", "Volunteer", "Attendance");
    private final JButton attendedButton = UITheme.primaryButton("Mark Attended");
    private final JButton announceButton = UITheme.secondaryButton("Announce Update");
    private final JButton undoButton = UITheme.ghostButton("Undo");

    public VolunteerAssignmentView(VolunteerController volunteerController, PickupController pickupController,
            EventController eventController, CommandInvoker invoker) {
        UITheme.install();
        this.volunteerController = volunteerController;
        this.pickupController = pickupController;
        this.eventController = eventController;
        this.invoker = invoker;

        UITheme.styleInput(targetBox);
        UITheme.styleInput(strategyBox);

        JPanel tables = new JPanel(new GridLayout(2, 1, 14, 14));
        tables.setOpaque(false);
        tables.add(rankedSection());
        tables.add(registrationsSection());

        JPanel body = new JPanel(new BorderLayout(14, 14));
        body.setBackground(UITheme.BG_APP);
        body.setBorder(new EmptyBorder(18, 22, 18, 22));
        body.add(selectionBar(), BorderLayout.NORTH);
        body.add(tables, BorderLayout.CENTER);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UITheme.BG_APP);
        root.add(BackBar.create(frame::dispose, "Assign Volunteers"), BorderLayout.NORTH);
        PickupOversightPanel oversight = new PickupOversightPanel(volunteerController, pickupController);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Matching", body);
        tabs.addTab("All pickup tasks", oversight);
        tabs.addChangeListener(e -> {
            if (tabs.getSelectedComponent() == oversight) {
                oversight.refresh();
            } else {
                loadTargets();
            }
        });
        root.add(tabs, BorderLayout.CENTER);

        targetBox.addActionListener(e -> SwingSupport.attempt(frame, this::onTargetChanged));
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(root);
        WindowManager.positionWindow(frame, 1040, 700, 840, 560);
    }

    @Override
    public void show() {
        WindowManager.bringToFront(frame);
        syncHistoryButtons();
        SwingSupport.load(frame, volunteerController::strategyNames, names -> {
            strategyBox.setModel(new DefaultComboBoxModel<>(names.toArray(new String[0])));
            loadTargets();
        });
    }

    private JPanel selectionBar() {
        JButton findButton = UITheme.primaryButton("Find Volunteers");
        findButton.addActionListener(e -> SwingSupport.attempt(frame, this::findVolunteers));

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        bar.setOpaque(false);
        JLabel tLbl = new JLabel("Task or event:");
        tLbl.setFont(UITheme.FONT_BODY_BOLD);
        JLabel sLbl = new JLabel("Rank by:");
        sLbl.setFont(UITheme.FONT_BODY_BOLD);
        bar.add(tLbl);
        bar.add(targetBox);
        bar.add(sLbl);
        bar.add(strategyBox);
        bar.add(findButton);
        return UITheme.titledCard("Match Volunteers (Strategy)", bar);
    }

    private JPanel rankedSection() {
        JButton assignButton = UITheme.primaryButton("Assign");
        assignButton.addActionListener(e -> SwingSupport.attempt(frame, this::assign));
        undoButton.addActionListener(e -> SwingSupport.attempt(frame, this::undoLast));

        JPanel card = UITheme.titledCard("Ranked Volunteers", UITheme.scrollPane(rankedTable));
        card.add(UITheme.actionBar(undoButton, assignButton), BorderLayout.SOUTH);
        return card;
    }

    private JPanel registrationsSection() {
        attendedButton.addActionListener(e -> SwingSupport.attempt(frame, this::markAttended));
        announceButton.addActionListener(e -> SwingSupport.attempt(frame, this::announce));

        JPanel card = UITheme.titledCard("Event Registrations", UITheme.scrollPane(registrationsTable));
        card.add(UITheme.actionBar(announceButton, attendedButton), BorderLayout.SOUTH);
        return card;
    }

    private void loadTargets() {
        SwingSupport.load(frame, this::openTargets, targets -> {
            targetBox.setModel(new DefaultComboBoxModel<>(targets.toArray(new Target[0])));
            onTargetChanged();
        });
    }

    private List<Target> openTargets() {
        List<Target> targets = new ArrayList<>();
        pickupController.listTasks().forEach(task -> targets.add(
                new Target(task.getId(), "Task #" + task.getId() + ": " + task.getItemsSummary(), false)));
        eventController.listEvents().forEach(event -> targets.add(
                new Target(event.getId(), "Event: " + event.getTitle(), true)));
        return targets;
    }

    private void onTargetChanged() {
        Target target = (Target) targetBox.getSelectedItem();
        boolean isEvent = target != null && target.isEvent();
        attendedButton.setEnabled(isEvent);
        announceButton.setEnabled(isEvent);
        SwingSupport.setRows(rankedTable, List.of());
        refreshRegistrations();
    }

    private void findVolunteers() {
        Target target = selectedTarget();
        String strategy = (String) strategyBox.getSelectedItem();
        SwingSupport.load(frame, () -> target.isEvent()
                ? volunteerController.rankForEvent(target.id(), strategy)
                : volunteerController.rankForTask(target.id(), strategy), this::showRanked);
    }

    private void showRanked(List<Volunteer> ranked) {
        List<Object[]> rows = new ArrayList<>();
        for (Volunteer volunteer : ranked) {
            rows.add(new Object[] { volunteer.getId(), rows.size() + 1, volunteer.getName(),
                    SwingSupport.orEmpty(volunteer.getAvailability()), volunteer.hasTransport() ? "Yes" : "No",
                    String.join(", ", volunteer.getSkills()), String.join(", ", volunteer.getPreferences()) });
        }
        SwingSupport.setRows(rankedTable, rows);
    }

    private void assign() {
        Target target = selectedTarget();
        int volunteerId = SwingSupport.selectedId(rankedTable);
        SwingSupport.run(frame, () -> {
            if (target.isEvent()) {
                eventController.registerVolunteer(target.id(), volunteerId);
            } else {
                invoker.execute(new AssignVolunteerCommand(pickupController, target.id(), volunteerId));
            }
        }, () -> {
            if (target.isEvent()) {
                refreshRegistrations();
            } else {
                loadTargets();
            }
            syncHistoryButtons();
            Dialogs.success(frame, "Assigned", "Volunteer assigned successfully.");
        });
    }

    private void markAttended() {
        int registrationId = SwingSupport.selectedId(registrationsTable);
        String hours = Dialogs.prompt(frame, "Mark Attendance", "Hours attended:", "2.0");
        if (hours != null) {
            double attended = SwingSupport.parseHours(hours);
            SwingSupport.run(frame, () -> invoker.execute(new MarkAttendanceCommand(
                    eventController, registrationId, EventRegistration.ATTENDED, attended)), () -> {
                refreshRegistrations();
                syncHistoryButtons();
                Dialogs.success(frame, "Attendance Recorded", "Hours credited to volunteer.");
            });
        }
    }

    private void announce() {
        Target target = selectedTarget();
        String message = Dialogs.prompt(frame, "Announce Update", "Message for registered volunteers:", "");
        if (message != null) {
            SwingSupport.run(frame, () -> invoker.execute(
                    new AnnounceEventCommand(eventController, target.id(), target.label(), message)), () -> {
                syncHistoryButtons();
                Dialogs.success(frame, "Announcement Sent", "Registered volunteers were notified.");
            });
        }
    }

    private void undoLast() {
        SwingSupport.load(frame, invoker::undoLast, undone -> {
            loadTargets();
            syncHistoryButtons();
            Dialogs.success(frame, "Undone", "Undone: " + undone.getDescription());
        });
    }

    private void syncHistoryButtons() {
        String nextUndo = invoker.peekUndoDescription();
        undoButton.setEnabled(invoker.canUndo());
        undoButton.setToolTipText(nextUndo == null ? "Nothing to undo" : "Undo: " + nextUndo);
    }

    private void refreshRegistrations() {
        Target target = (Target) targetBox.getSelectedItem();
        if (target == null || !target.isEvent()) {
            SwingSupport.setRows(registrationsTable, List.of());
            return;
        }
        SwingSupport.load(frame, () -> eventController.listRegistrationsForEvent(target.id()), registrations -> {
            List<Object[]> rows = new ArrayList<>();
            for (EventRegistration registration : registrations) {
                rows.add(new Object[] { registration.getId(), registration.getVolunteer().getName(),
                        registration.getAttendanceStatus() });
            }
            SwingSupport.setRows(registrationsTable, rows);
        });
    }

    private Target selectedTarget() {
        Target target = (Target) targetBox.getSelectedItem();
        if (target == null) {
            throw new IllegalStateException("There are no open tasks or events.");
        }
        return target;
    }
}
