package foodbridge.views;

import java.awt.BorderLayout;
import java.awt.FlowLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

/**
 * Consistent top navigation bar with a styled "← Back" button and optional page title / trailing widget.
 */
public final class BackBar {
    private BackBar() {
    }

    public static JPanel create(Runnable onBack) {
        return create(onBack, null, null);
    }

    public static JPanel create(Runnable onBack, String title) {
        return create(onBack, title, null);
    }

    public static JPanel create(Runnable onBack, String title, JComponent trailing) {
        UITheme.install();
        JButton back = UITheme.ghostButton("← Back");
        back.addActionListener(e -> onBack.run());

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        left.setOpaque(false);
        left.add(back);
        if (title != null && !title.isBlank()) {
            JLabel heading = new JLabel(title);
            heading.setFont(UITheme.FONT_TITLE);
            heading.setForeground(UITheme.TEXT_PRIMARY);
            left.add(heading);
        }

        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBackground(UITheme.BG_SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UITheme.BORDER),
                new EmptyBorder(12, 18, 12, 18)));
        bar.add(left, BorderLayout.WEST);
        if (trailing != null) {
            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            right.setOpaque(false);
            right.add(trailing);
            bar.add(right, BorderLayout.EAST);
        }
        return bar;
    }
}
