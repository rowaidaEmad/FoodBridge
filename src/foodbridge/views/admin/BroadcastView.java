package foodbridge.views.admin;

import java.awt.BorderLayout;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

import foodbridge.controllers.NotificationController;
import foodbridge.models.operations.Event;
import foodbridge.models.operations.Notification;
import foodbridge.patterns.adapter.DeliveryReceipt;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/**
 * Admin broadcast screen (H-04): send to a role, an event's volunteers or a public social post, over
 * In-App / Email / SMS / Social, and see the delivery log. Talks only to NotificationController.
 */
// TODO N-02: guard with SEND_BROADCASTS via Nader's proxy
public class BroadcastView extends ModuleView {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final String ALL_USERS = "All Users";
    private static final String ALL_DONORS = "All Donors";
    private static final String ALL_VOLUNTEERS = "All Volunteers";
    private static final String ALL_BENEFICIARIES = "All Beneficiaries";
    private static final String SPECIFIC_EVENT = "Specific Event";
    private static final String SOCIAL_PUBLIC = "Social Media Public";
    private static final String SOCIAL = "SOCIAL";

    private final int adminId;
    private final NotificationController controller;
    private final JComboBox<String> target = new JComboBox<>(
            new String[] { ALL_USERS, ALL_DONORS, ALL_VOLUNTEERS, ALL_BENEFICIARIES, SPECIFIC_EVENT, SOCIAL_PUBLIC });
    private final JComboBox<String> channel = new JComboBox<>(
            new String[] { NotificationController.ALL, "IN_APP", "EMAIL", "SMS", SOCIAL });
    private final JComboBox<Event> event = new JComboBox<>();
    private final JTextField subject = new JTextField();
    private final JTextArea body = new JTextArea(4, 40);
    private final DefaultTableModel log = tableModel("Date", "Channel", "Recipient", "Subject", "Status", "Reference");

    private record Data(List<Event> events, List<Notification> log) { }

    public BroadcastView(int adminId, NotificationController controller) {
        super("FoodBridge - Broadcasts", 1000, 700);
        this.adminId = adminId;
        this.controller = controller;
        body.setLineWrap(true);
        body.setWrapStyleWord(true);
        target.addActionListener(e -> targetChanged());
        targetChanged();

        JPanel form = form();
        field(form, "Send to", target);
        field(form, "Channel", channel);
        field(form, "Event", event);
        field(form, "Subject", subject);
        field(form, "Message", scroll(body));
        JPanel formCard = UITheme.titledCard("New broadcast", form);
        formCard.add(UITheme.actionBar(primaryButton("Send", this::send)), BorderLayout.SOUTH);

        JTable logTable = table(log);
        logTable.getColumnModel().getColumn(3).setPreferredWidth(220);

        content.add(formCard, BorderLayout.NORTH);
        content.add(UITheme.titledCard("Delivery log (Email, SMS, Social)", scroll(logTable)), BorderLayout.CENTER);
        content.add(UITheme.actionBar(ghostButton("Refresh", this::refresh)), BorderLayout.SOUTH);
    }

    @Override
    protected void refresh() {
        task(() -> new Data(controller.listEvents(), controller.deliveryLog()), data -> {
            Object selected = event.getSelectedItem();
            choices(event, data.events());
            for (int i = 0; i < event.getItemCount(); i++) {
                if (selected instanceof Event e && event.getItemAt(i).getId() == e.getId()) {
                    event.setSelectedIndex(i);
                }
            }
            showLog(data.log());
        });
    }

    /** Event list only for Specific Event; a public post always uses SOCIAL. */
    private void targetChanged() {
        String chosen = (String) target.getSelectedItem();
        event.setEnabled(SPECIFIC_EVENT.equals(chosen));
        boolean social = SOCIAL_PUBLIC.equals(chosen);
        if (social) {
            channel.setSelectedItem(SOCIAL);
        } else if (SOCIAL.equals(channel.getSelectedItem())) {
            channel.setSelectedItem(NotificationController.ALL);
        }
        channel.setEnabled(!social);
    }

    private void send() {
        String chosen = (String) target.getSelectedItem();
        String via = (String) channel.getSelectedItem();
        String title = subject.getText().trim();
        String text = body.getText().trim();
        if (SOCIAL.equals(via) && !SOCIAL_PUBLIC.equals(chosen)) {
            throw new IllegalArgumentException("SOCIAL posts publicly: choose \"" + SOCIAL_PUBLIC + "\".");
        }
        if (SPECIFIC_EVENT.equals(chosen)) {
            Event selected = (Event) event.getSelectedItem();
            if (selected == null) {
                throw new IllegalArgumentException("Select an event.");
            }
            // Blank subject and message send the standard reminder.
            task(() -> controller.notifyEventVolunteers(selected.getId(), title, text, via),
                    sent -> done("Sent " + sent + " message(s) to the volunteers of " + selected.getTitle()
                            + " by " + channelText(via) + "."));
            return;
        }
        if (text.isEmpty()) {
            throw new IllegalArgumentException("Enter a message to send.");
        }
        if (SOCIAL_PUBLIC.equals(chosen)) {
            task(() -> controller.postToSocial(adminId, title, text), this::posted);
            return;
        }
        String role = switch (chosen) {
            case ALL_USERS -> NotificationController.ALL;
            case ALL_DONORS -> "DONOR";
            case ALL_VOLUNTEERS -> "VOLUNTEER";
            default -> "BENEFICIARY";
        };
        task(() -> controller.broadcast(role, title, text, via),
                sent -> done("Sent " + sent + " message(s) to " + chosen.substring(4).toLowerCase()
                        + " by " + channelText(via) + "."));
    }

    private static String channelText(String via) {
        return NotificationController.ALL.equals(via) ? "In-App, Email and SMS" : via;
    }

    private void posted(DeliveryReceipt receipt) {
        if (receipt.isSent()) {
            done("Posted publicly: " + receipt.getExternalReference() + "\n" + receipt.getDetail());
        } else {
            error(new IllegalStateException("Post failed: " + receipt.getDetail()));
            refresh();
        }
    }

    private void done(String text) {
        subject.setText("");
        body.setText("");
        message(text);
        refresh();
    }

    private void showLog(List<Notification> entries) {
        log.setRowCount(0);
        for (Notification n : entries) {
            String recipient = SOCIAL.equals(n.getChannel())
                    ? "Public (by #" + n.getRecipientId() + ")"
                    : "User #" + n.getRecipientId();
            log.addRow(new Object[] { n.getCreatedAt().format(WHEN), n.getChannel(), recipient,
                    n.getSubject() == null ? "" : n.getSubject(), n.getDeliveryStatus(),
                    n.getExternalReference() == null ? "" : n.getExternalReference() });
        }
    }
}
