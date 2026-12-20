package foodbridge.views;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

/**
 * Shared base shell for FoodBridge module screens: consistent header bar, modern card/table/form
 * styling, async SwingWorker execution with loading indicator, and parent-centered dialogs.
 */
public abstract class ModuleView implements View {
    protected final JFrame frame;
    protected final JPanel content = new JPanel(new BorderLayout(16, 16));
    private final JLabel statusLabel = UITheme.pillBadge("Ready", UITheme.BG_SURFACE_ALT, UITheme.TEXT_MUTED);
    private boolean busy;
    private Runnable onBack = () -> { };

    protected ModuleView(String title, int width, int height) {
        UITheme.install();
        frame = new JFrame(title);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        int w = Math.max(width, 640);
        int h = Math.max(height, 420);
        String headerTitle = title.startsWith("FoodBridge - ") ? title.substring("FoodBridge - ".length()) : title;

        content.setBackground(UITheme.BG_APP);
        content.setBorder(new EmptyBorder(18, 22, 18, 22));

        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(UITheme.BG_APP);
        page.add(BackBar.create(this::back, headerTitle, statusLabel), BorderLayout.NORTH);
        page.add(content, BorderLayout.CENTER);

        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                onBack.run();
            }
        });
        frame.setContentPane(page);
        WindowManager.positionWindow(frame, w, h, Math.min(w, 600), Math.min(h, 380));
    }

    /** What Back does after this page closes (returns focus cleanly to HomeView). */
    public final void setOnBack(Runnable action) {
        onBack = action;
    }

    public final boolean isOpen() {
        return frame.isDisplayable() && frame.isVisible();
    }

    public final void focus() {
        WindowManager.bringToFront(frame);
        refresh();
    }

    private void back() {
        frame.dispose();
        onBack.run();
    }

    @Override
    public void show() {
        WindowManager.bringToFront(frame);
        refresh();
    }

    public final void close() {
        frame.dispose();
    }

    protected abstract void refresh();

    protected final <T> void task(Supplier<T> operation, Consumer<T> success) {
        if (busy) {
            return;
        }
        busy = true;
        setStatus("Loading...", UITheme.WARNING_SOFT, UITheme.WARNING);
        Map<Component, Boolean> enabled = new LinkedHashMap<>();
        disable(content, enabled);
        frame.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() {
                return operation.get();
            }

            @Override
            protected void done() {
                enabled.forEach(Component::setEnabled);
                busy = false;
                frame.setCursor(Cursor.getDefaultCursor());
                try {
                    T value = get();
                    setStatus("Ready", UITheme.SUCCESS_SOFT, UITheme.SUCCESS);
                    if (frame.isDisplayable()) {
                        success.accept(value);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    setStatus("Cancelled", UITheme.BG_SURFACE_ALT, UITheme.TEXT_MUTED);
                } catch (ExecutionException e) {
                    setStatus("Action failed", UITheme.DANGER_SOFT, UITheme.DANGER);
                    if (frame.isDisplayable()) {
                        error(e.getCause());
                    }
                } catch (RuntimeException e) {
                    setStatus("Action failed", UITheme.DANGER_SOFT, UITheme.DANGER);
                    if (frame.isDisplayable()) {
                        error(e);
                    }
                }
            }
        }.execute();
    }

    private void setStatus(String text, java.awt.Color bg, java.awt.Color fg) {
        statusLabel.setText(text);
        statusLabel.setBackground(bg);
        statusLabel.setForeground(fg);
        statusLabel.repaint();
    }

    private void disable(Component component, Map<Component, Boolean> enabled) {
        enabled.put(component, component.isEnabled());
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                disable(child, enabled);
            }
        }
        component.setEnabled(false);
    }

    protected final void error(Throwable e) {
        Dialogs.error(frame, e);
    }

    protected final void message(String text) {
        Dialogs.success(frame, "FoodBridge", text);
    }

    protected final JButton button(String text, Runnable action) {
        JButton btn = UITheme.secondaryButton(text);
        return wireButton(btn, action);
    }

    protected final JButton primaryButton(String text, Runnable action) {
        JButton btn = UITheme.primaryButton(text);
        return wireButton(btn, action);
    }

    protected final JButton dangerButton(String text, Runnable action) {
        JButton btn = UITheme.dangerButton(text);
        return wireButton(btn, action);
    }

    protected final JButton ghostButton(String text, Runnable action) {
        JButton btn = UITheme.ghostButton(text);
        return wireButton(btn, action);
    }

    private JButton wireButton(JButton btn, Runnable action) {
        btn.addActionListener(e -> {
            try {
                action.run();
            } catch (RuntimeException ex) {
                error(ex);
            }
        });
        return btn;
    }

    protected static DefaultTableModel tableModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    protected static JTable table(DefaultTableModel model) {
        JTable table = new JTable(model);
        table.setAutoCreateRowSorter(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UITheme.styleTable(table);
        if (model.getColumnCount() > 0 && "ID".equals(model.getColumnName(0))) {
            table.getColumnModel().getColumn(0).setMaxWidth(64);
            table.getColumnModel().getColumn(0).setPreferredWidth(54);
        }
        return table;
    }

    protected static JScrollPane scroll(Component component) {
        return UITheme.scrollPane(component);
    }

    /** Clean aligned form card using GridBagLayout (labels fixed left, inputs expand cleanly right). */
    protected static JPanel form() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(UITheme.BG_SURFACE);
        panel.setBorder(new EmptyBorder(8, 12, 8, 12));
        panel.putClientProperty("fb.formRow", 0);
        return panel;
    }

    protected static void field(JPanel panel, String label, Component input) {
        int row = panel.getClientProperty("fb.formRow") instanceof Integer r ? r : 0;
        if (input instanceof JComponent jc) {
            UITheme.styleInput(jc);
        }
        JLabel lbl = new JLabel(label);
        lbl.setFont(UITheme.FONT_BODY_BOLD);
        lbl.setForeground(UITheme.TEXT_SECONDARY);

        GridBagConstraints lc = new GridBagConstraints();
        lc.gridx = 0;
        lc.gridy = row;
        lc.anchor = GridBagConstraints.WEST;
        lc.insets = new Insets(4, 0, 4, 14);
        panel.add(lbl, lc);

        GridBagConstraints ic = new GridBagConstraints();
        ic.gridx = 1;
        ic.gridy = row;
        ic.weightx = 1.0;
        ic.fill = GridBagConstraints.HORIZONTAL;
        ic.insets = new Insets(4, 0, 4, 0);
        if (input instanceof JScrollPane) {
            ic.weighty = 1.0;
            ic.fill = GridBagConstraints.BOTH;
        }
        panel.add(input, ic);

        panel.putClientProperty("fb.formRow", row + 1);
    }

    protected static <T> void choices(JComboBox<T> combo, List<T> values) {
        combo.removeAllItems();
        values.forEach(combo::addItem);
    }
}
