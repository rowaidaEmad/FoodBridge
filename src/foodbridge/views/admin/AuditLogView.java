package foodbridge.views.admin;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import foodbridge.models.operations.AuditLogEntry;
import foodbridge.patterns.command.Command;
import foodbridge.patterns.command.CommandInvoker;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/**
 * Displays the persistent PostgreSQL audit_logs trail alongside session Undo
 * controls backed by CommandInvoker.
 */
public class AuditLogView extends ModuleView {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final CommandInvoker invoker;
    private final DefaultTableModel rows = tableModel("ID", "Time", "Actor", "Command", "Status", "Description");
    private final JTable table = table(rows);
    private final JLabel stackSummary = UITheme.pillBadge("Session undo stack: 0",
            UITheme.BG_SURFACE_ALT, UITheme.TEXT_SECONDARY);
    private final JButton undoBtn;

    public AuditLogView(CommandInvoker invoker) {
        super("FoodBridge - Audit log & Undo", 1100, 650);
        this.invoker = invoker;

        undoBtn = button("Undo last", this::undoLast);

        JPanel topStrip = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        topStrip.setOpaque(false);
        topStrip.add(stackSummary);

        JPanel actions = UITheme.actionBar(
                ghostButton("Refresh", this::refresh),
                undoBtn);

        content.add(topStrip, BorderLayout.NORTH);
        content.add(UITheme.titledCard("Command Audit Log (PostgreSQL audit_logs)", scroll(table)), BorderLayout.CENTER);
        content.add(actions, BorderLayout.SOUTH);
        syncHistoryButtons();
    }

    @Override
    protected void refresh() {
        task(() -> invoker.getRecentAuditLogs(150), entries -> {
            showEntries(entries);
            syncHistoryButtons();
        });
    }

    private void showEntries(List<AuditLogEntry> entries) {
        rows.setRowCount(0);
        for (AuditLogEntry e : entries) {
            rows.addRow(new Object[] {
                    e.getId(),
                    e.getCreatedAt() != null ? e.getCreatedAt().format(WHEN) : "",
                    e.getActorName(),
                    e.getCommandName(),
                    e.getStatus(),
                    e.getDescription()
            });
        }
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
        undoBtn.setToolTipText(nextUndo == null ? "Nothing to undo in this session" : "Undo: " + nextUndo);

        Command top = invoker.getUndoStackSnapshot().isEmpty() ? null : invoker.getUndoStackSnapshot().get(0);
        String summary = "Session undo stack: " + invoker.undoDepth()
                + (top != null ? "  •  Next undo: " + top.getDescription() : "");
        stackSummary.setText(summary);
    }
}
