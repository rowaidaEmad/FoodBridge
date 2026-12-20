package foodbridge.views;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;

/**
 * Clean read-only date field that opens a styled calendar popup when clicked.
 */
public class DatePicker extends JPanel {
    private static final DateTimeFormatter MONTH_TITLE = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final JTextField field = new JTextField(11);
    private final JPopupMenu popup = new JPopupMenu();
    private final JLabel monthLabel = new JLabel("", SwingConstants.CENTER);
    private final JPanel daysGrid = new JPanel(new GridLayout(0, 7, 4, 4));
    private LocalDate date;
    private LocalDate minDate;
    private YearMonth shownMonth = YearMonth.now();

    public DatePicker() {
        super(new BorderLayout(4, 0));
        UITheme.install();
        setOpaque(false);
        setPreferredSize(new Dimension(180, 34));

        field.setEditable(false);
        UITheme.styleInput(field);
        field.setBackground(Color.WHITE);
        field.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        field.setToolTipText("Click to pick a date");
        field.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                openPopup();
            }
        });

        JButton open = UITheme.secondaryButton("▾");
        open.setBorder(new EmptyBorder(4, 10, 4, 10));
        open.setPreferredSize(new Dimension(34, 34));
        open.setFocusable(false);
        open.addActionListener(e -> openPopup());

        add(field, BorderLayout.CENTER);
        add(open, BorderLayout.EAST);

        popup.setBorder(new LineBorder(UITheme.BORDER_STRONG, 1, true));
        popup.add(calendarPanel());
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
        field.setText(date == null ? "" : date.toString());
    }

    /** Days before this one are disabled in the calendar. */
    public void setMinDate(LocalDate minDate) {
        this.minDate = minDate;
    }

    private JPanel calendarPanel() {
        JButton prev = UITheme.ghostButton("‹");
        prev.setBorder(new EmptyBorder(4, 10, 4, 10));
        prev.addActionListener(e -> showMonth(shownMonth.minusMonths(1)));

        JButton next = UITheme.ghostButton("›");
        next.setBorder(new EmptyBorder(4, 10, 4, 10));
        next.addActionListener(e -> showMonth(shownMonth.plusMonths(1)));

        monthLabel.setFont(UITheme.FONT_BODY_BOLD);
        monthLabel.setForeground(UITheme.TEXT_PRIMARY);

        JPanel header = new JPanel(new BorderLayout(6, 0));
        header.setBackground(UITheme.BG_SURFACE);
        header.setBorder(new EmptyBorder(0, 0, 8, 0));
        header.add(prev, BorderLayout.WEST);
        header.add(monthLabel, BorderLayout.CENTER);
        header.add(next, BorderLayout.EAST);

        daysGrid.setBackground(UITheme.BG_SURFACE);

        JButton todayBtn = UITheme.ghostButton("Today");
        todayBtn.setBorder(new EmptyBorder(4, 10, 4, 10));
        todayBtn.addActionListener(e -> {
            LocalDate today = LocalDate.now();
            if (minDate == null || !today.isBefore(minDate)) {
                setDate(today);
                popup.setVisible(false);
            }
        });

        JButton clear = UITheme.ghostButton("Clear");
        clear.setBorder(new EmptyBorder(4, 10, 4, 10));
        clear.addActionListener(e -> {
            setDate(null);
            popup.setVisible(false);
        });

        JPanel footer = new JPanel(new BorderLayout(6, 0));
        footer.setBackground(UITheme.BG_SURFACE);
        footer.setBorder(new EmptyBorder(8, 0, 0, 0));
        footer.add(todayBtn, BorderLayout.WEST);
        footer.add(clear, BorderLayout.EAST);

        JPanel panel = new JPanel(new BorderLayout(6, 6));
        panel.setBackground(UITheme.BG_SURFACE);
        panel.setBorder(new EmptyBorder(10, 12, 10, 12));
        panel.add(header, BorderLayout.NORTH);
        panel.add(daysGrid, BorderLayout.CENTER);
        panel.add(footer, BorderLayout.SOUTH);
        return panel;
    }

    private void openPopup() {
        shownMonth = YearMonth.from(date != null ? date : LocalDate.now());
        showMonth(shownMonth);
        popup.show(this, 0, getHeight() + 2);
    }

    private void showMonth(YearMonth month) {
        shownMonth = month;
        monthLabel.setText(month.format(MONTH_TITLE));
        daysGrid.removeAll();
        for (DayOfWeek day : DayOfWeek.values()) {
            JLabel dow = new JLabel(day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), SwingConstants.CENTER);
            dow.setFont(UITheme.FONT_SMALL_BOLD);
            dow.setForeground(UITheme.TEXT_MUTED);
            daysGrid.add(dow);
        }
        for (int i = 1; i < month.atDay(1).getDayOfWeek().getValue(); i++) {
            daysGrid.add(new JLabel());
        }
        LocalDate today = LocalDate.now();
        for (int d = 1; d <= month.lengthOfMonth(); d++) {
            LocalDate day = month.atDay(d);
            boolean enabled = minDate == null || !day.isBefore(minDate);
            boolean selected = day.equals(date);
            JButton button = new JButton(String.valueOf(d));
            button.setMargin(new Insets(4, 4, 4, 4));
            button.setPreferredSize(new Dimension(34, 30));
            button.setFocusPainted(false);
            button.setEnabled(enabled);
            button.setFont(selected || day.equals(today) ? UITheme.FONT_SMALL_BOLD : UITheme.FONT_SMALL);
            button.setBackground(selected ? UITheme.PRIMARY : (day.equals(today) ? UITheme.PRIMARY_TINT : UITheme.BG_SURFACE));
            button.setForeground(selected ? Color.WHITE : (enabled ? UITheme.TEXT_PRIMARY : UITheme.BORDER_STRONG));
            button.setBorder(BorderFactory.createLineBorder(selected ? UITheme.PRIMARY : UITheme.BORDER, 1));
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            button.addActionListener(e -> {
                setDate(day);
                popup.setVisible(false);
            });
            daysGrid.add(button);
        }
        daysGrid.revalidate();
        daysGrid.repaint();
        popup.pack();
    }
}
