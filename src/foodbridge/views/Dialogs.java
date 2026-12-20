package foodbridge.views;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Window;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

/**
 * Consistent, parent-centered modal dialogs for errors, confirmations, prompts, and previews.
 * Uses standard JOptionPane where GUI smoke tests expect it while keeping messages cleanly wrapped.
 */
public final class Dialogs {
    private Dialogs() {
    }

    public static void info(Component parent, String title, String message) {
        showMessage(parent, title, message, JOptionPane.INFORMATION_MESSAGE);
    }

    public static void success(Component parent, String title, String message) {
        showMessage(parent, title, message, JOptionPane.INFORMATION_MESSAGE);
    }

    public static void warning(Component parent, String title, String message) {
        showMessage(parent, title, message, JOptionPane.WARNING_MESSAGE);
    }

    public static void error(Component parent, Throwable cause) {
        String title = cause instanceof SecurityException ? "Access Denied" : "Could Not Complete Action";
        String msg = cause instanceof NumberFormatException
                ? "Please enter a valid number."
                : (cause == null || cause.getMessage() == null || cause.getMessage().isBlank()
                        ? "Could not complete this action."
                        : cause.getMessage());
        error(parent, title, msg);
    }

    public static void error(Component parent, String title, String message) {
        showMessage(parent, title, message, JOptionPane.ERROR_MESSAGE);
    }

    public static boolean confirm(Component parent, String title, String message, String confirmLabel, boolean danger) {
        Window owner = resolveWindow(parent);
        Object[] options = { confirmLabel, "Cancel" };
        int choice = JOptionPane.showOptionDialog(owner, wrappedMessage(message), title,
                JOptionPane.YES_NO_OPTION, danger ? JOptionPane.WARNING_MESSAGE : JOptionPane.QUESTION_MESSAGE,
                null, options, options[1]);
        return choice == 0;
    }

    public static String prompt(Component parent, String title, String label, String initialValue) {
        Window owner = resolveWindow(parent);
        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.setOpaque(false);
        body.setPreferredSize(new Dimension(360, 68));
        JLabel lbl = new JLabel(label);
        lbl.setFont(UITheme.FONT_BODY_BOLD);
        lbl.setForeground(UITheme.TEXT_PRIMARY);
        JTextField field = new JTextField(initialValue == null ? "" : initialValue);
        UITheme.styleInput(field);
        body.add(lbl, BorderLayout.NORTH);
        body.add(field, BorderLayout.CENTER);

        int choice = JOptionPane.showConfirmDialog(owner, body, title, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE);
        return choice == JOptionPane.OK_OPTION ? field.getText() : null;
    }

    /** Clean modal document viewer (used for certificates, food item details, etc.). */
    public static void textPreview(Component parent, String title, String content, String actionLabel,
            Consumer<String> onAction) {
        Window owner = resolveWindow(parent);
        JDialog dialog = new JDialog(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JTextArea area = new JTextArea(content);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(UITheme.FONT_MONO);
        area.setBackground(UITheme.BG_SURFACE);
        area.setForeground(UITheme.TEXT_PRIMARY);
        area.setBorder(new EmptyBorder(12, 14, 12, 14));
        area.setCaretPosition(0);

        JButton closeBtn = UITheme.secondaryButton("Close");
        closeBtn.addActionListener(e -> dialog.dispose());

        JPanel actions;
        if (actionLabel != null && onAction != null) {
            JButton primary = UITheme.primaryButton(actionLabel);
            primary.addActionListener(e -> onAction.accept(area.getText()));
            actions = UITheme.actionBar(primary, closeBtn);
        } else {
            actions = UITheme.actionBar(closeBtn);
        }

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(UITheme.BG_APP);
        root.setBorder(new EmptyBorder(16, 18, 16, 18));
        root.add(UITheme.scrollPane(area), BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setSize(680, 480);
        dialog.setMinimumSize(new Dimension(480, 340));
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private static void showMessage(Component parent, String title, String message, int type) {
        Window owner = resolveWindow(parent);
        JOptionPane.showMessageDialog(owner, wrappedMessage(message), title, type);
    }

    private static Component wrappedMessage(String message) {
        String safe = message == null ? "" : message;
        if (safe.length() < 70 && !safe.contains("\n")) {
            JLabel label = new JLabel(safe);
            label.setFont(UITheme.FONT_BODY);
            label.setForeground(UITheme.TEXT_PRIMARY);
            return label;
        }
        JTextArea area = new JTextArea(safe);
        area.setEditable(false);
        area.setOpaque(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(UITheme.FONT_BODY);
        area.setForeground(UITheme.TEXT_PRIMARY);
        area.setColumns(42);
        area.setSize(new Dimension(380, Short.MAX_VALUE));
        return area;
    }

    private static Window resolveWindow(Component parent) {
        if (parent instanceof Window w) {
            return w;
        }
        if (parent != null) {
            Window ancestor = SwingUtilities.getWindowAncestor(parent);
            if (ancestor != null) {
                return ancestor;
            }
        }
        for (Window w : Window.getWindows()) {
            if (w.isVisible() && w.isActive()) {
                return w;
            }
        }
        for (Window w : Window.getWindows()) {
            if (w.isVisible()) {
                return w;
            }
        }
        return null;
    }
}
