package foodbridge.views.auth;

import java.awt.BorderLayout;
import java.time.format.DateTimeFormatter;

import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import foodbridge.controllers.NotificationController;
import foodbridge.models.operations.Notification;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/**
 * Logged-in user's notifications inbox, newest first; talks only to NotificationController.
 */
public class NotificationsView extends ModuleView {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final NotificationController notificationController;
    private final int userId;
    private final DefaultTableModel rows = tableModel("ID", "Date", "Message", "Status");
    private final JTable table = table(rows);

    public NotificationsView(int userId, NotificationController notificationController) {
        super("FoodBridge - Notifications", 900, 560);
        this.notificationController = notificationController;
        this.userId = userId;
        table.getColumnModel().getColumn(2).setPreferredWidth(480);

        JPanel actions = UITheme.actionBar(
                ghostButton("Refresh", this::refresh),
                primaryButton("Mark selected as read", this::markRead));

        content.add(UITheme.titledCard("Inbox", scroll(table)), BorderLayout.CENTER);
        content.add(actions, BorderLayout.SOUTH);
    }

    @Override
    protected void refresh() {
        task(() -> notificationController.listForUser(userId), list -> {
            rows.setRowCount(0);
            for (Notification n : list) {
                rows.addRow(new Object[] { n.getId(), n.getCreatedAt().format(WHEN), n.getMessage(),
                        n.isRead() ? "Read" : "New" });
            }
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
}
