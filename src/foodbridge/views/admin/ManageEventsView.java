package foodbridge.views.admin;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerDateModel;
import javax.swing.table.DefaultTableModel;

import foodbridge.controllers.EventController;
import foodbridge.models.lookups.EventType;
import foodbridge.models.operations.Event;
import foodbridge.models.operations.EventRegistration;
import foodbridge.patterns.command.AnnounceEventCommand;
import foodbridge.patterns.command.CancelEventCommand;
import foodbridge.patterns.command.CommandInvoker;
import foodbridge.patterns.command.MarkAttendanceCommand;
import foodbridge.patterns.command.SendEventReminderCommand;
import foodbridge.patterns.command.UpdateEventCommand;
import foodbridge.patterns.iterator.EventCatalog;
import foodbridge.patterns.iterator.EventIterator;
import foodbridge.views.DatePicker;
import foodbridge.views.Dialogs;
import foodbridge.views.ModuleView;
import foodbridge.views.SwingSupport;
import foodbridge.views.UITheme;

/**
 * Admin event management screen; talks only to EventController (protected by EventServiceProxy)
 * and routes state-changing actions through CommandInvoker for Undo and audit logging.
 */
public class ManageEventsView extends ModuleView {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final EventController eventController;
    private final CommandInvoker invoker;
    private final DefaultTableModel events = tableModel(
            "ID", "Title", "Type", "Date", "Location", "Required skill", "Seats", "Status");
    private final JTable eventTable = table(events);
    private final DefaultTableModel registrations = tableModel("Ticket", "Volunteer", "Registered at", "Attendance");
    private final JTable regTable = table(registrations);
    private final JTextField title = new JTextField();
    private final JTextField description = new JTextField();
    private final DatePicker date = new DatePicker();
    private final JSpinner time = new JSpinner(new SpinnerDateModel());
    private final JTextField location = new JTextField();
    private final JComboBox<EventType> type = new JComboBox<>();
    private final JTextField skill = new JTextField();
    private final JTextField capacityField = new JTextField();
    private final JComboBox<String> eventFilter = new JComboBox<>(new String[] { "All events", "Upcoming only" });
    private final JButton undoBtn;
    private EventCatalog catalog = new EventCatalog(List.of());
    private Map<Integer, Integer> regCounts = Map.of();
    private List<Event> loaded = List.of();
    private List<EventRegistration> loadedRegistrations = List.of();

    private record Data(List<Event> events, List<EventType> types, Map<Integer, Integer> counts) { }

    public ManageEventsView(EventController eventController, CommandInvoker invoker) {
        super("FoodBridge - Manage events", 1220, 760);
        this.eventController = eventController;
        this.invoker = invoker;
        date.setMinDate(LocalDate.now());
        time.setEditor(new JSpinner.DateEditor(time, "HH:mm"));
        type.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                    boolean focus) {
                return super.getListCellRendererComponent(list, value instanceof EventType t ? t.getName() : value,
                        index, selected, focus);
            }
        });

        // Compact 2-column-pair form card so tables have generous vertical space
        JPanel formGrid = new JPanel(new GridBagLayout());
        formGrid.setOpaque(false);
        addPair(formGrid, 0, 0, "Title", title);
        addPair(formGrid, 0, 2, "Type", type);
        addPair(formGrid, 1, 0, "Date", date);
        addPair(formGrid, 1, 2, "Time", time);
        addPair(formGrid, 2, 0, "Location", location);
        addPair(formGrid, 2, 2, "Required skill (optional)", skill);
        addPair(formGrid, 3, 0, "Description", description);
        addPair(formGrid, 3, 2, "Capacity (optional)", capacityField);

        JPanel formCard = UITheme.titledCard("Event Details", formGrid);

        undoBtn = ghostButton("Undo", this::undoLast);

        JPanel actions = UITheme.actionBar(
                ghostButton("Refresh", this::refresh),
                undoBtn,
                button("Load selected", this::loadSelected),
                button("Send reminder", this::sendReminder),
                button("Announce", this::announce),
                button("Update selected", this::update),
                dangerButton("Cancel selected", this::cancel),
                primaryButton("Create event", this::create));

        eventTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showRegistrations();
            }
        });

        UITheme.styleInput(eventFilter);
        eventFilter.addActionListener(e -> renderEvents());
        JPanel filterBar = new JPanel(new BorderLayout(8, 0));
        filterBar.setOpaque(false);
        JLabel filterLbl = new JLabel("Show");
        filterLbl.setFont(UITheme.FONT_BODY_BOLD);
        filterLbl.setForeground(UITheme.TEXT_SECONDARY);
        filterBar.add(filterLbl, BorderLayout.WEST);
        filterBar.add(eventFilter, BorderLayout.CENTER);

        JPanel eventsBody = new JPanel(new BorderLayout(0, 8));
        eventsBody.setOpaque(false);
        eventsBody.add(filterBar, BorderLayout.NORTH);
        eventsBody.add(scroll(eventTable), BorderLayout.CENTER);

        JPanel eventsCard = UITheme.titledCard("Events", eventsBody);
        JPanel regsCard = UITheme.titledCard("Registered Volunteers & Tickets", scroll(regTable));
        regsCard.add(UITheme.actionBar(
                button("Check in by ticket", this::checkInByTicket),
                button("Mark attended", this::markAttended)), BorderLayout.SOUTH);

        JSplitPane lists = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, eventsCard, regsCard);
        lists.setResizeWeight(0.62);
        lists.setBorder(null);
        lists.setOpaque(false);

        content.add(formCard, BorderLayout.NORTH);
        content.add(lists, BorderLayout.CENTER);
        content.add(actions, BorderLayout.SOUTH);
        syncHistoryButtons();
    }

    private static void addPair(JPanel panel, int row, int col, String label, JComponent input) {
        UITheme.styleInput(input);
        JLabel lbl = new JLabel(label);
        lbl.setFont(UITheme.FONT_BODY_BOLD);
        lbl.setForeground(UITheme.TEXT_SECONDARY);

        GridBagConstraints lc = new GridBagConstraints();
        lc.gridx = col;
        lc.gridy = row;
        lc.anchor = GridBagConstraints.WEST;
        lc.insets = new Insets(5, col == 0 ? 0 : 18, 5, 10);
        panel.add(lbl, lc);

        GridBagConstraints ic = new GridBagConstraints();
        ic.gridx = col + 1;
        ic.gridy = row;
        ic.weightx = 1.0;
        ic.fill = GridBagConstraints.HORIZONTAL;
        ic.insets = new Insets(5, 0, 5, 0);
        panel.add(input, ic);
    }

    @Override
    protected void refresh() {
        task(() -> {
            List<Event> evs = eventController.listEvents();
            List<EventType> types = eventController.listEventTypes();
            Map<Integer, Integer> counts = new HashMap<>();
            for (Event ev : evs) {
                counts.put(ev.getId(), eventController.countRegistrationsForEvent(ev.getId()));
            }
            return new Data(evs, types, counts);
        }, data -> {
            type.removeAllItems();
            for (EventType eventType : data.types()) {
                type.addItem(eventType);
            }
            loaded = data.events();
            regCounts = data.counts();
            catalog = new EventCatalog(loaded);
            renderEvents();
            registrations.setRowCount(0);
            loadedRegistrations = List.of();
            syncHistoryButtons();
        });
    }

    /** Populates the Events table using EventCatalog's selected EventIterator. */
    private void renderEvents() {
        events.setRowCount(0);
        boolean upcomingOnly = "Upcoming only".equals(eventFilter.getSelectedItem());
        EventIterator iterator = upcomingOnly ? catalog.createUpcomingIterator() : catalog.createIterator();
        while (iterator.hasNext()) {
            Event e = iterator.next();
            int claimed = regCounts.getOrDefault(e.getId(), 0);
            String seats = e.getCapacity() == null ? claimed + " / Unlimited" : claimed + " / " + e.getCapacity();
            events.addRow(new Object[] {
                    e.getId(),
                    e.getTitle(),
                    e.getType() != null ? e.getType().getName() : "",
                    e.getDate() != null ? e.getDate().format(WHEN) : "",
                    e.getLocation(),
                    e.getRequiredSkill(),
                    seats,
                    e.getStatus()
            });
        }
    }

    private void create() {
        Event event = fromForm();
        task(() -> eventController.createEvent(event), id -> {
            message("Event #" + id + " created.");
            clearForm();
            refresh();
        });
    }

    private void loadSelected() {
        Event e = selected();
        title.setText(e.getTitle());
        description.setText(e.getDescription() == null ? "" : e.getDescription());
        date.setDate(e.getDate().toLocalDate());
        time.setValue(Date.from(e.getDate().atZone(ZoneId.systemDefault()).toInstant()));
        location.setText(e.getLocation() == null ? "" : e.getLocation());
        skill.setText(e.getRequiredSkill() == null ? "" : e.getRequiredSkill());
        capacityField.setText(e.getCapacity() == null ? "" : String.valueOf(e.getCapacity()));
        for (int i = 0; i < type.getItemCount(); i++) {
            if (type.getItemAt(i).getId() == e.getType().getId()) {
                type.setSelectedIndex(i);
            }
        }
    }

    private void update() {
        Event current = selected();
        if (current.isCancelled()) {
            throw new IllegalArgumentException("Cancelled events can't be updated.");
        }
        Event data = fromForm();
        task(() -> {
            invoker.execute(new UpdateEventCommand(eventController, current.getId(), data));
            return true;
        }, ok -> {
            message("Event updated. Registered volunteers were notified.");
            refresh();
        });
    }

    private void cancel() {
        Event current = selected();
        if (!Dialogs.confirm(frame, "Cancel Event",
                "Cancel \"" + current.getTitle() + "\"? Registered volunteers will be notified.",
                "Cancel Event", true)) {
            return;
        }
        task(() -> {
            invoker.execute(new CancelEventCommand(eventController, current.getId(), current.getTitle()));
            return true;
        }, ok -> {
            message("Event cancelled. Registered volunteers were notified.");
            refresh();
        });
    }

    private void sendReminder() {
        Event current = selected();
        if (current.isCancelled()) {
            throw new IllegalArgumentException("Cannot send reminders for a cancelled event.");
        }
        JComboBox<String> channelBox = new JComboBox<>(new String[] { "IN_APP", "EMAIL", "SMS" });
        UITheme.styleInput(channelBox);
        int choice = JOptionPane.showConfirmDialog(frame, channelBox,
                "Send reminder for \"" + current.getTitle() + "\" via:", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }
        String channel = (String) channelBox.getSelectedItem();
        SendEventReminderCommand cmd = new SendEventReminderCommand(eventController, current, channel);
        task(() -> {
            invoker.execute(cmd);
            return cmd.getDeliveredCount();
        }, count -> {
            syncHistoryButtons();
            message(count == 0
                    ? "No active registered attendees found for this event."
                    : "Sent " + channel + " reminder (with ticket codes) to " + count + " attendee(s).");
        });
    }

    private void announce() {
        Event current = selected();
        String text = Dialogs.prompt(frame, "Announce Update",
                "Message to volunteers of \"" + current.getTitle() + "\":", "");
        if (text == null) {
            return;
        }
        task(() -> {
            invoker.execute(new AnnounceEventCommand(eventController, current, text));
            return true;
        }, ok -> {
            syncHistoryButtons();
            message("Announcement sent to registered volunteers.");
        });
    }

    private void checkInByTicket() {
        String code = Dialogs.prompt(frame, "Check In by Ticket",
                "Enter attendee ticket code (e.g., TKT-E1-V5-0001):", "");
        if (code == null) {
            return;
        }
        task(() -> eventController.getRegistrationByTicket(code), reg -> {
            String hoursText = Dialogs.prompt(frame, "Confirm Ticket Check-In",
                    "Ticket: " + reg.getTicketCode()
                            + "\nEvent: " + reg.getEvent().getTitle()
                            + "\nAttendee: " + reg.getVolunteer().getName()
                            + "\n\nHours attended:",
                    "2.0");
            if (hoursText == null) {
                return;
            }
            double hours = SwingSupport.parseHours(hoursText);
            task(() -> {
                invoker.execute(new MarkAttendanceCommand(eventController, reg.getId(),
                        EventRegistration.ATTENDED, hours));
                return true;
            }, ok -> {
                message("Checked in " + reg.getVolunteer().getName() + " (" + reg.getTicketCode()
                        + ") and credited " + hours + "h.");
                showRegistrations();
                syncHistoryButtons();
            });
        });
    }

    private void markAttended() {
        int row = regTable.getSelectedRow();
        if (row < 0) {
            throw new IllegalArgumentException("Select a registered volunteer first.");
        }
        EventRegistration reg = loadedRegistrations.get(regTable.convertRowIndexToModel(row));
        String hoursText = Dialogs.prompt(frame, "Mark Attendance",
                "Hours attended by " + reg.getVolunteer().getName() + ":", "2.0");
        if (hoursText == null) {
            return;
        }
        double hours = SwingSupport.parseHours(hoursText);
        task(() -> {
            invoker.execute(new MarkAttendanceCommand(eventController, reg.getId(), EventRegistration.ATTENDED, hours));
            return true;
        }, ok -> {
            message("Attendance recorded and hours credited.");
            showRegistrations();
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

    private void showRegistrations() {
        int row = eventTable.getSelectedRow();
        registrations.setRowCount(0);
        loadedRegistrations = List.of();
        if (row < 0) {
            return;
        }
        int modelRow = eventTable.convertRowIndexToModel(row);
        int id = ((Number) events.getValueAt(modelRow, 0)).intValue();
        task(() -> eventController.listRegistrationsForEvent(id), list -> {
            loadedRegistrations = list;
            for (EventRegistration r : list) {
                registrations.addRow(new Object[] {
                        r.getTicketCode() != null ? r.getTicketCode() : "-",
                        r.getVolunteer().getName(),
                        r.getRegisteredAt().format(WHEN),
                        r.getAttendanceStatus()
                });
            }
            syncHistoryButtons();
        });
    }

    private Event selected() {
        int row = eventTable.getSelectedRow();
        if (row < 0) {
            throw new IllegalArgumentException("Select an event first.");
        }
        int modelRow = eventTable.convertRowIndexToModel(row);
        int id = ((Number) events.getValueAt(modelRow, 0)).intValue();
        return loaded.stream().filter(e -> e.getId() == id).findFirst().orElseThrow();
    }

    private Event fromForm() {
        if (date.getDate() == null) {
            throw new IllegalArgumentException("Pick the event date.");
        }
        LocalTime at = ((Date) time.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalTime()
                .withSecond(0).withNano(0);
        Event event = new Event();
        event.setTitle(title.getText());
        event.setDescription(description.getText());
        event.reschedule(LocalDateTime.of(date.getDate(), at));
        event.setLocation(location.getText());
        event.setRequiredSkill(skill.getText());
        event.setCapacity(parseCapacity(capacityField.getText()));
        event.setType((EventType) type.getSelectedItem());
        return event;
    }

    private static Integer parseCapacity(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            int value = Integer.parseInt(text.trim());
            if (value <= 0) {
                throw new IllegalArgumentException("Capacity must be a positive whole number.");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Capacity must be a positive whole number (or leave blank for unlimited).");
        }
    }

    private void clearForm() {
        title.setText("");
        description.setText("");
        date.setDate(null);
        location.setText("");
        skill.setText("");
        capacityField.setText("");
    }
}
