package foodbridge.views.volunteer;

import java.awt.BorderLayout;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.IOException;
import java.nio.file.Files;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import foodbridge.controllers.EventController;
import foodbridge.controllers.VolunteerController;
import foodbridge.models.operations.Event;
import foodbridge.models.operations.EventRegistration;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.iterator.EventAggregate;
import foodbridge.patterns.iterator.EventCatalog;
import foodbridge.patterns.iterator.EventIterator;
import foodbridge.patterns.iterator.VolunteerEventSchedule;
import foodbridge.views.Dialogs;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;
import foodbridge.views.WindowManager;

/**
 * Volunteer event browsing, registration & ticketing screen; talks only to EventController / VolunteerController
 * and traverses events through EventCatalog and VolunteerEventSchedule iterators.
 */
public class EventRegistrationView extends ModuleView {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String FILTER_UPCOMING = "Upcoming events";
    private static final String FILTER_MATCHING = "Matching my skills";
    private static final String MINE_ALL = "All registrations";
    private static final String MINE_UPCOMING = "Upcoming only";

    private final EventController eventController;
    private final VolunteerController volunteerController;
    private final int volunteerId;
    private final DefaultTableModel events = tableModel(
            "ID", "Title", "Type", "Date", "Location", "Required skill", "Seats");
    private final JTable eventTable = table(events);
    private final DefaultTableModel mine = tableModel("Ticket", "Event", "Date", "Status", "Attendance");
    private final JTable mineTable = table(mine);
    private final JComboBox<String> catalogFilter = new JComboBox<>(new String[] { FILTER_UPCOMING, FILTER_MATCHING });
    private final JComboBox<String> scheduleFilter = new JComboBox<>(new String[] { MINE_ALL, MINE_UPCOMING });

    private EventCatalog catalog = new EventCatalog(List.of());
    private VolunteerEventSchedule schedule = new VolunteerEventSchedule(List.of());
    private Map<Integer, EventRegistration> registrationByEvent = Map.of();
    private Map<Integer, Integer> regCounts = Map.of();
    private List<EventRegistration> displayedRegistrations = List.of();
    private Volunteer currentVolunteer;

    private record Data(List<Event> events, List<EventRegistration> mine, Volunteer volunteer,
            Map<Integer, Integer> counts) { }

    public EventRegistrationView(int volunteerId, EventController eventController) {
        this(volunteerId, eventController, null);
    }

    public EventRegistrationView(int volunteerId, EventController eventController,
            VolunteerController volunteerController) {
        super("FoodBridge - Events", 1040, 680);
        this.eventController = eventController;
        this.volunteerController = volunteerController;
        this.volunteerId = volunteerId;

        UITheme.styleInput(catalogFilter);
        UITheme.styleInput(scheduleFilter);
        catalogFilter.addActionListener(e -> renderCatalog());
        scheduleFilter.addActionListener(e -> renderSchedule());

        JPanel upcomingBody = new JPanel(new BorderLayout(0, 8));
        upcomingBody.setOpaque(false);
        upcomingBody.add(filterStrip("Show", catalogFilter), BorderLayout.NORTH);
        upcomingBody.add(scroll(eventTable), BorderLayout.CENTER);

        JPanel mineBody = new JPanel(new BorderLayout(0, 8));
        mineBody.setOpaque(false);
        mineBody.add(filterStrip("Show", scheduleFilter), BorderLayout.NORTH);
        mineBody.add(scroll(mineTable), BorderLayout.CENTER);

        JPanel upcomingCard = UITheme.titledCard("Upcoming Events", upcomingBody);
        JPanel mineCard = UITheme.titledCard("My Registrations & Tickets", mineBody);

        JSplitPane lists = new JSplitPane(JSplitPane.VERTICAL_SPLIT, upcomingCard, mineCard);
        lists.setResizeWeight(0.55);
        lists.setBorder(null);
        lists.setOpaque(false);

        JPanel actions = UITheme.actionBar(
                ghostButton("Refresh", this::refresh),
                button("View ticket", this::viewTicket),
                primaryButton("Register for selected event", this::register));

        content.add(lists, BorderLayout.CENTER);
        content.add(actions, BorderLayout.SOUTH);
    }

    private static JPanel filterStrip(String label, JComboBox<String> combo) {
        JPanel strip = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        strip.setOpaque(false);
        JLabel lbl = new JLabel(label);
        lbl.setFont(UITheme.FONT_BODY_BOLD);
        lbl.setForeground(UITheme.TEXT_SECONDARY);
        strip.add(lbl);
        strip.add(combo);
        return strip;
    }

    @Override
    protected void refresh() {
        task(() -> {
            Volunteer v = volunteerController != null ? volunteerController.getVolunteer(volunteerId) : null;
            List<Event> evs = eventController.listEvents();
            List<EventRegistration> myRegs = eventController.listVolunteerRegistrations(volunteerId);
            Map<Integer, Integer> counts = new HashMap<>();
            for (Event ev : evs) {
                counts.put(ev.getId(), eventController.countRegistrationsForEvent(ev.getId()));
            }
            return new Data(evs, myRegs, v, counts);
        }, data -> {
            currentVolunteer = data.volunteer();
            regCounts = data.counts();
            catalog = new EventCatalog(data.events());
            schedule = new VolunteerEventSchedule(data.mine());
            Map<Integer, EventRegistration> byEvent = new HashMap<>();
            for (EventRegistration r : data.mine()) {
                if (r.getEvent() != null) {
                    byEvent.put(r.getEvent().getId(), r);
                }
            }
            registrationByEvent = byEvent;
            renderCatalog();
            renderSchedule();
        });
    }

    /** Populates the Upcoming Events table using EventCatalog iterators. */
    private void renderCatalog() {
        events.setRowCount(0);
        boolean matchingOnly = FILTER_MATCHING.equals(catalogFilter.getSelectedItem()) && currentVolunteer != null;
        EventIterator iterator = matchingOnly
                ? catalog.createSkillMatchedIterator(currentVolunteer)
                : catalog.createUpcomingIterator();
        while (iterator.hasNext()) {
            Event e = iterator.next();
            int claimed = regCounts.getOrDefault(e.getId(), 0);
            String seats = e.getCapacity() == null ? "Unlimited" : claimed + " / " + e.getCapacity();
            events.addRow(new Object[] {
                    e.getId(),
                    e.getTitle(),
                    e.getType() != null ? e.getType().getName() : "",
                    e.getDate() != null ? e.getDate().format(WHEN) : "",
                    e.getLocation(),
                    e.getRequiredSkill(),
                    seats
            });
        }
    }

    /** Populates My Registrations uniformly via VolunteerEventSchedule (EventAggregate). */
    private void renderSchedule() {
        mine.setRowCount(0);
        List<EventRegistration> shown = new ArrayList<>();
        EventAggregate source = schedule;
        EventIterator iterator = MINE_UPCOMING.equals(scheduleFilter.getSelectedItem())
                ? source.createUpcomingIterator()
                : source.createIterator();
        while (iterator.hasNext()) {
            Event e = iterator.next();
            EventRegistration reg = registrationByEvent.get(e.getId());
            if (reg != null) {
                shown.add(reg);
            }
            mine.addRow(new Object[] {
                    reg != null && reg.getTicketCode() != null ? reg.getTicketCode() : "-",
                    e.getTitle(),
                    e.getDate() != null ? e.getDate().format(WHEN) : "",
                    e.getStatus(),
                    reg != null ? reg.getAttendanceStatus() : EventRegistration.REGISTERED
            });
        }
        displayedRegistrations = shown;
    }

    private void viewTicket() {
        int row = mineTable.getSelectedRow();
        if (row < 0) {
            throw new IllegalArgumentException("Select one of your registrations first.");
        }
        int modelRow = mineTable.convertRowIndexToModel(row);
        if (modelRow >= displayedRegistrations.size()) {
            throw new IllegalArgumentException("Ticket details are unavailable.");
        }
        EventRegistration reg = displayedRegistrations.get(modelRow);
        showTicketDialog(reg);
    }

    private void showTicketDialog(EventRegistration reg) {
        String ticketText = reg.formatTicket();
        JDialog dialog = new JDialog(frame, "Event Ticket — " + reg.getTicketCode(),
                Dialog.ModalityType.APPLICATION_MODAL);
        JTextArea area = new JTextArea(ticketText, 13, 44);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        area.setBorder(new EmptyBorder(12, 14, 12, 14));

        JButton saveBtn = UITheme.primaryButton("Save to File");
        saveBtn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setSelectedFile(new java.io.File((reg.getTicketCode() != null ? reg.getTicketCode() : "ticket") + ".txt"));
            if (chooser.showSaveDialog(dialog) == JFileChooser.APPROVE_OPTION) {
                try {
                    Files.writeString(chooser.getSelectedFile().toPath(), ticketText);
                    Dialogs.success(dialog, "Ticket Saved", "Saved ticket to " + chooser.getSelectedFile().getName());
                } catch (IOException ex) {
                    Dialogs.error(dialog, "Save Failed", ex.getMessage());
                }
            }
        });
        JButton closeBtn = UITheme.secondaryButton("Close");
        closeBtn.addActionListener(e -> dialog.dispose());

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(UITheme.BG_APP);
        root.setBorder(new EmptyBorder(16, 18, 16, 18));
        root.add(UITheme.scrollPane(area), BorderLayout.CENTER);
        root.add(UITheme.actionBar(saveBtn, closeBtn), BorderLayout.SOUTH);

        dialog.setContentPane(root);
        WindowManager.positionWindow(dialog, 560, 380, 460, 320);
        dialog.setVisible(true);
    }

    private void register() {
        int row = eventTable.getSelectedRow();
        if (row < 0) {
            throw new IllegalArgumentException("Select an event first.");
        }
        int modelRow = eventTable.convertRowIndexToModel(row);
        int eventId = ((Number) events.getValueAt(modelRow, 0)).intValue();
        task(() -> {
            eventController.registerVolunteer(eventId, volunteerId);
            return eventController.listVolunteerRegistrations(volunteerId).stream()
                    .filter(r -> r.getEvent() != null && r.getEvent().getId() == eventId)
                    .map(EventRegistration::getTicketCode)
                    .findFirst()
                    .orElse(null);
        }, ticketCode -> {
            String note = ticketCode != null
                    ? "Registered! Your ticket code is " + ticketCode + ".\nYou will be notified if this event changes."
                    : "Registered! You will be notified if this event changes.";
            message(note);
            refresh();
        });
    }
}
