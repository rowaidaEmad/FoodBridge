package foodbridge.views;

import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

/**
 * Shared Swing helpers with consistent modern styling and centered error dialogs.
 */
public final class SwingSupport {
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final int ID_COLUMN_WIDTH = 64;

    private SwingSupport() {
    }

    /** Runs a screen action and shows any failure in a parent-centered dialog. */
    public static void attempt(Component parent, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            Dialogs.error(parent, e);
        }
    }

    /** Runs work off the UI thread, blocking clicks on the window until it finishes. */
    public static <T> void load(Component parent, Supplier<T> work, Consumer<T> then) {
        JRootPane root = SwingUtilities.getRootPane(parent);
        JPanel blocker = new JPanel();
        blocker.setOpaque(false);
        blocker.addMouseListener(new MouseAdapter() { });
        blocker.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        root.setGlassPane(blocker);
        blocker.setVisible(true);

        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() {
                return work.get();
            }

            @Override
            protected void done() {
                blocker.setVisible(false);
                try {
                    T result = get();
                    attempt(parent, () -> then.accept(result));
                } catch (ExecutionException e) {
                    Dialogs.error(parent, e.getCause());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    public static void run(Component parent, Runnable work, Runnable then) {
        load(parent, () -> {
            work.run();
            return null;
        }, ignored -> then.run());
    }

    public static JTable readOnlyTable(String... columns) {
        UITheme.install();
        JTable table = new JTable(new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        });
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        UITheme.styleTable(table);
        if (columns.length > 0 && "ID".equals(columns[0])) {
            table.getColumnModel().getColumn(0).setMaxWidth(ID_COLUMN_WIDTH);
            table.getColumnModel().getColumn(0).setPreferredWidth(54);
        }
        return table;
    }

    public static JScrollPane scroll(JTable table, int width, int height) {
        JScrollPane pane = UITheme.scrollPane(table);
        pane.setPreferredSize(new Dimension(width, height));
        return pane;
    }

    public static void setRows(JTable table, List<Object[]> rows) {
        DefaultTableModel model = (DefaultTableModel) table.getModel();
        model.setRowCount(0);
        rows.forEach(model::addRow);
    }

    /** The id in the first column of the selected row (handles row sorters safely). */
    public static int selectedId(JTable table) {
        int row = table.getSelectedRow();
        if (row < 0) {
            throw new IllegalStateException("Select a row first.");
        }
        int modelRow = table.convertRowIndexToModel(row);
        return ((Number) table.getModel().getValueAt(modelRow, 0)).intValue();
    }

    public static double parseHours(String text) {
        try {
            return Double.parseDouble(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Enter the hours as a number.");
        }
    }

    public static String formatDateTime(LocalDateTime value) {
        return value == null ? "" : value.format(DATE_TIME_FORMAT);
    }

    public static String orEmpty(String value) {
        return value == null ? "" : value;
    }

    public static List<String> splitValues(String text) {
        return Arrays.asList(text.split(","));
    }
}
