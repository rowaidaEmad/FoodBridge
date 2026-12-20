package foodbridge.views.auth;

import java.awt.BorderLayout;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import foodbridge.controllers.NotificationController;
import foodbridge.models.operations.Notification;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/**
 * Logged-in user's notifications inbox, newest first; talks only to NotificationController.
 * Shows the channel each message came by (In-App, Email, SMS) and the unread count.
 */
public class NotificationsView extends ModuleView {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final int MESSAGE_COLUMN = 4;

    private final NotificationController notificationController;
    private final int userId;
    private final DefaultTableModel rows = tableModel("ID", "Date", "Channel", "Subject", "Message", "Status");
    private final JTable table = table(rows);
    private final JLabel unread = UITheme.pillBadge("Unread: 0", UITheme.NOTIFICATION_ORANGE, UITheme.TEXT_ON_DARK);

    private record Inbox(List<Notification> notifications, int unread) { }

    public NotificationsView(int userId, NotificationController notificationController) {
        super("FoodBridge - Notifications", 900, 560);
        this.notificationController = notificationController;
        this.userId = userId;
        table.getColumnModel().getColumn(3).setPreferredWidth(160);
        table.getColumnModel().getColumn(MESSAGE_COLUMN).setPreferredWidth(420);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(unread, BorderLayout.WEST);

        JPanel actions = UITheme.actionBar(
                ghostButton("Refresh", this::refresh),
                button("Mark all as read", this::markAllRead),
                primaryButton("Mark selected as read", this::markRead));

        content.add(top, BorderLayout.NORTH);
        content.add(UITheme.titledCard("Inbox", scroll(table)), BorderLayout.CENTER);
        content.add(actions, BorderLayout.SOUTH);
    }

    @Override
    protected void refresh() {
        task(() -> new Inbox(notificationController.listForUser(userId), notificationController.unreadCount(userId)),
                inbox -> {
                    rows.setRowCount(0);
                    for (Notification n : inbox.notifications()) {
                        rows.addRow(new Object[] { n.getId(), n.getCreatedAt().format(WHEN), channelLabel(n),
                                n.getSubject() == null ? "" : n.getSubject(), n.getMessage(), status(n) });
                    }
                    unread.setText("Unread: " + inbox.unread());
                });
    }

    private void markRead() {
        int row = table.getSelectedRow();
        if (row < 0) {
            throw new IllegalArgumentException("Select a notification first.");
        }
        int modelRow = table.convertRowIndexToModel(row);
        int id = ((Number) rows.getValueAt(modelRow, 0)).intValue();
        task(() -> {
            notificationController.markAsRead(id);
            return true;
        }, ok -> refresh());
    }

    private void markAllRead() {
        task(() -> notificationController.markAllAsRead(userId), changed -> refresh());
    }

    private static String channelLabel(Notification n) {
        String channel = n.getChannel() == null ? "IN_APP" : n.getChannel();
        return switch (channel) {
            case "IN_APP" -> "In-App";
            case "EMAIL" -> "Email";
            case "SMS" -> "SMS";
            case "SOCIAL" -> "Social";
            default -> channel;
        };
    }

    /** A delivery that failed (e.g. no phone number on file) says so; otherwise New / Read. */
    private static String status(Notification n) {
        if ("FAILED".equals(n.getDeliveryStatus())) {
            return "Not delivered";
        }
        return n.isRead() ? "Read" : "New";
    }
}
