package foodbridge.views.volunteer;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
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
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/**
 * Volunteer event browsing & registration screen; talks only to EventController / VolunteerController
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
    private final DefaultTableModel events = tableModel("ID", "Title", "Type", "Date", "Location", "Required skill");
    private final JTable eventTable = table(events);
    private final DefaultTableModel mine = tableModel("Event", "Date", "Status", "Attendance");
    private final JComboBox<String> catalogFilter = new JComboBox<>(new String[] { FILTER_UPCOMING, FILTER_MATCHING });
    private final JComboBox<String> scheduleFilter = new JComboBox<>(new String[] { MINE_ALL, MINE_UPCOMING });

    private EventCatalog catalog = new EventCatalog(List.of());
    private VolunteerEventSchedule schedule = new VolunteerEventSchedule(List.of());
    private Map<Integer, String> attendanceByEvent = Map.of();
    private Volunteer currentVolunteer;

    private record Data(List<Event> events, List<EventRegistration> mine, Volunteer volunteer) { }

    public EventRegistrationView(int volunteerId, EventController eventController) {
        this(volunteerId, eventController, null);
    }

    public EventRegistrationView(int volunteerId, EventController eventController,
            VolunteerController volunteerController) {
        super("FoodBridge - Events", 980, 660);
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
        mineBody.add(scroll(table(mine)), BorderLayout.CENTER);

        JPanel upcomingCard = UITheme.titledCard("Upcoming Events", upcomingBody);
        JPanel mineCard = UITheme.titledCard("My Registrations", mineBody);

        JSplitPane lists = new JSplitPane(JSplitPane.VERTICAL_SPLIT, upcomingCard, mineCard);
        lists.setResizeWeight(0.55);
        lists.setBorder(null);
        lists.setOpaque(false);

        JPanel actions = UITheme.actionBar(
                ghostButton("Refresh", this::refresh),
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
            return new Data(eventController.listEvents(), eventController.listVolunteerRegistrations(volunteerId), v);
        }, data -> {
            currentVolunteer = data.volunteer();
            catalog = new EventCatalog(data.events());
            schedule = new VolunteerEventSchedule(data.mine());
            Map<Integer, String> statuses = new HashMap<>();
            for (EventRegistration r : data.mine()) {
                if (r.getEvent() != null) {
                    statuses.put(r.getEvent().getId(), r.getAttendanceStatus());
                }
            }
            attendanceByEvent = statuses;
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
            events.addRow(new Object[] {
                    e.getId(),
                    e.getTitle(),
                    e.getType() != null ? e.getType().getName() : "",
                    e.getDate() != null ? e.getDate().format(WHEN) : "",
                    e.getLocation(),
                    e.getRequiredSkill()
            });
        }
    }

    /** Populates My Registrations uniformly via VolunteerEventSchedule (EventAggregate). */
    private void renderSchedule() {
        mine.setRowCount(0);
        EventAggregate source = schedule;
        EventIterator iterator = MINE_UPCOMING.equals(scheduleFilter.getSelectedItem())
                ? source.createUpcomingIterator()
                : source.createIterator();
        while (iterator.hasNext()) {
            Event e = iterator.next();
            mine.addRow(new Object[] {
                    e.getTitle(),
                    e.getDate() != null ? e.getDate().format(WHEN) : "",
                    e.getStatus(),
                    attendanceByEvent.getOrDefault(e.getId(), EventRegistration.REGISTERED)
            });
        }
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
            return true;
        }, ok -> {
            message("Registered! You will be notified if this event changes.");
            refresh();
        });
    }
}
