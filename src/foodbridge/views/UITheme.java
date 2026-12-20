package foodbridge.views;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.text.JTextComponent;

/**
 * Centralized modern, minimalistic visual design system for FoodBridge.
 * Uses pure JDK Swing (no external dependencies) so colors, fonts, buttons,
 * cards, inputs, and tables stay consistent across Linux, Windows, and macOS.
 */
public final class UITheme {
    // Palette — calm non-profit food-rescue aesthetic (Deep Teal + Warm Slate)
    public static final Color BG_APP = new Color(0xF4, 0xF6, 0xF9);
    public static final Color BG_SURFACE = Color.WHITE;
    public static final Color BG_SURFACE_ALT = new Color(0xF8, 0xFA, 0xFC);
    public static final Color BG_SIDEBAR = new Color(0x0F, 0x17, 0x2A);
    public static final Color BG_SIDEBAR_HOVER = new Color(0x1E, 0x29, 0x3B);

    public static final Color BORDER = new Color(0xE2, 0xE8, 0xF0);
    public static final Color BORDER_STRONG = new Color(0xCB, 0xD5, 0xE1);

    public static final Color TEXT_PRIMARY = new Color(0x0F, 0x17, 0x2A);
    public static final Color TEXT_SECONDARY = new Color(0x47, 0x55, 0x69);
    public static final Color TEXT_MUTED = new Color(0x64, 0x74, 0x8B);
    public static final Color TEXT_ON_DARK = new Color(0xF8, 0xFA, 0xFC);
    public static final Color TEXT_ON_DARK_MUTED = new Color(0x94, 0xA3, 0xB8);

    public static final Color PRIMARY = new Color(0x0F, 0x76, 0x6E);
    public static final Color PRIMARY_HOVER = new Color(0x11, 0x5E, 0x59);
    public static final Color PRIMARY_SOFT = new Color(0xCC, 0xFB, 0xF1);
    public static final Color PRIMARY_TINT = new Color(0xF0, 0xFD, 0xFA);

    public static final Color SUCCESS = new Color(0x05, 0x96, 0x69);
    public static final Color SUCCESS_SOFT = new Color(0xEC, 0xFD, 0xF5);
    public static final Color WARNING = new Color(0xB4, 0x53, 0x09);
    public static final Color WARNING_SOFT = new Color(0xFF, 0xFB, 0xEB);
    public static final Color DANGER = new Color(0xDC, 0x26, 0x26);
    public static final Color DANGER_HOVER = new Color(0xB9, 0x1C, 0x1C);
    public static final Color DANGER_SOFT = new Color(0xFE, 0xF2, 0xF2);
    public static final Color INFO = new Color(0x03, 0x69, 0xA1);
    public static final Color INFO_SOFT = new Color(0xF0, 0xF9, 0xFF);
    public static final Color HOVER_BLUE_BG = new Color(0xEF, 0xF6, 0xFF);
    public static final Color HOVER_BLUE_BORDER = new Color(0x60, 0xA5, 0xFA);
    public static final Color HOVER_BLUE_TEXT = new Color(0x1D, 0x4E, 0xD8);
    public static final Color NOTIFICATION_ORANGE = new Color(0xF9, 0x73, 0x16);

    // Typography
    public static final Font FONT_HERO = new Font(Font.SANS_SERIF, Font.BOLD, 24);
    public static final Font FONT_TITLE = new Font(Font.SANS_SERIF, Font.BOLD, 19);
    public static final Font FONT_SECTION = new Font(Font.SANS_SERIF, Font.BOLD, 14);
    public static final Font FONT_BODY = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
    public static final Font FONT_BODY_BOLD = new Font(Font.SANS_SERIF, Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    public static final Font FONT_SMALL_BOLD = new Font(Font.SANS_SERIF, Font.BOLD, 12);
    public static final Font FONT_MONO = new Font(Font.MONOSPACED, Font.PLAIN, 13);

    private static boolean installed;

    private UITheme() {
    }

    /** Installs consistent global Swing UI defaults once per JVM. */
    public static synchronized void install() {
        if (installed) {
            return;
        }
        installed = true;
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {
            // Fall back to default look-and-feel if unavailable.
        }

        UIManager.put("Panel.background", BG_APP);
        UIManager.put("Viewport.background", BG_SURFACE);
        UIManager.put("ScrollPane.background", BG_SURFACE);
        UIManager.put("SplitPane.background", BG_APP);
        UIManager.put("SplitPane.dividerSize", 8);
        UIManager.put("OptionPane.background", BG_SURFACE);
        UIManager.put("OptionPane.messageForeground", TEXT_PRIMARY);
        UIManager.put("OptionPane.messageFont", FONT_BODY);
        UIManager.put("OptionPane.buttonFont", FONT_BODY_BOLD);

        UIManager.put("Label.font", FONT_BODY);
        UIManager.put("Label.foreground", TEXT_PRIMARY);
        UIManager.put("Button.font", FONT_BODY_BOLD);
        UIManager.put("Button.background", BG_SURFACE);
        UIManager.put("Button.foreground", TEXT_PRIMARY);
        UIManager.put("Button.focus", new Color(0, 0, 0, 0));

        UIManager.put("TextField.font", FONT_BODY);
        UIManager.put("TextField.background", BG_SURFACE);
        UIManager.put("TextField.foreground", TEXT_PRIMARY);
        UIManager.put("PasswordField.font", FONT_BODY);
        UIManager.put("PasswordField.background", BG_SURFACE);
        UIManager.put("TextArea.font", FONT_BODY);
        UIManager.put("TextArea.background", BG_SURFACE);
        UIManager.put("ComboBox.font", FONT_BODY);
        UIManager.put("ComboBox.background", BG_SURFACE);
        UIManager.put("ComboBox.foreground", TEXT_PRIMARY);
        UIManager.put("ComboBox.selectionBackground", PRIMARY_SOFT);
        UIManager.put("ComboBox.selectionForeground", TEXT_PRIMARY);
        UIManager.put("Spinner.font", FONT_BODY);
        UIManager.put("CheckBox.font", FONT_BODY);
        UIManager.put("CheckBox.background", BG_SURFACE);
        UIManager.put("CheckBox.foreground", TEXT_PRIMARY);

        UIManager.put("Table.font", FONT_BODY);
        UIManager.put("Table.background", BG_SURFACE);
        UIManager.put("Table.foreground", TEXT_PRIMARY);
        UIManager.put("Table.selectionBackground", PRIMARY_SOFT);
        UIManager.put("Table.selectionForeground", TEXT_PRIMARY);
        UIManager.put("Table.gridColor", BORDER);
        UIManager.put("TableHeader.font", FONT_SMALL_BOLD);
        UIManager.put("TableHeader.background", BG_SURFACE_ALT);
        UIManager.put("TableHeader.foreground", TEXT_SECONDARY);

        UIManager.put("TabbedPane.font", FONT_BODY_BOLD);
        UIManager.put("TabbedPane.background", BG_APP);
        UIManager.put("TabbedPane.selected", BG_SURFACE);
        UIManager.put("TabbedPane.contentAreaColor", BG_SURFACE);
        UIManager.put("TabbedPane.focus", new Color(0, 0, 0, 0));
        UIManager.put("TabbedPane.tabInsets", new Insets(8, 16, 8, 16));

        UIManager.put("List.font", FONT_BODY);
        UIManager.put("List.background", BG_SURFACE);
        UIManager.put("List.selectionBackground", PRIMARY_SOFT);
        UIManager.put("List.selectionForeground", TEXT_PRIMARY);
        UIManager.put("TitledBorder.font", FONT_SECTION);
        UIManager.put("TitledBorder.titleColor", TEXT_PRIMARY);
        UIManager.put("ToolTip.background", BG_SIDEBAR);
        UIManager.put("ToolTip.foreground", TEXT_ON_DARK);
        UIManager.put("ToolTip.font", FONT_SMALL);
    }

    // ---- Buttons ------------------------------------------------------------------------------

    public static JButton primaryButton(String text) {
        return createStyledButton(text, PRIMARY, PRIMARY_HOVER, Color.WHITE, PRIMARY, 10, 18);
    }

    public static JButton secondaryButton(String text) {
        return createStyledButton(text, BG_SURFACE, BG_SURFACE_ALT, TEXT_PRIMARY, BORDER_STRONG, 9, 16);
    }

    public static JButton dangerButton(String text) {
        return createStyledButton(text, DANGER_SOFT, new Color(0xFE, 0xE2, 0xE2), DANGER, new Color(0xFC, 0xA5, 0xA5), 9, 16);
    }

    public static JButton ghostButton(String text) {
        return createStyledButton(text, BG_APP, BORDER, TEXT_SECONDARY, BORDER, 7, 13);
    }

    public static JButton sidebarButton(String text, boolean danger) {
        Color base = BG_SIDEBAR;
        Color hover = danger ? new Color(0x45, 0x1A, 0x1A) : BG_SIDEBAR_HOVER;
        Color fg = danger ? new Color(0xFC, 0xA5, 0xA5) : TEXT_ON_DARK;
        Color border = danger ? new Color(0x7F, 0x1D, 0x1D) : new Color(0x1E, 0x29, 0x3B);
        JButton btn = createStyledButton(text, base, hover, fg, border, 10, 14);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        return btn;
    }

    /**
     * Sidebar button that paints an orange unread badge circle on the right when unreadCount > 0.
     * Keeps getText() unchanged for clean test compatibility.
     */
    public static BadgeSidebarButton notificationSidebarButton(String text) {
        return new BadgeSidebarButton(text);
    }

    /**
     * Large, clean minimalistic workspace tile button with an icon badge and soft blue hover state.
     */
    public static JButton tileButton(String text, Icon icon, boolean compact) {
        return new TileButton(text, icon, compact);
    }

    /** Sidebar button with an optional orange unread-count circle painted on the right. */
    public static final class BadgeSidebarButton extends JButton {
        private boolean hovered;
        private int unreadCount;

        BadgeSidebarButton(String text) {
            super(text);
            setFont(FONT_BODY_BOLD);
            setForeground(TEXT_ON_DARK);
            setOpaque(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setHorizontalAlignment(SwingConstants.LEFT);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(10, 14, 10, 38));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        public void setUnreadCount(int count) {
            this.unreadCount = Math.max(0, count);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            g2.setColor(hovered ? BG_SIDEBAR_HOVER : BG_SIDEBAR);
            g2.fillRoundRect(0, 0, w - 1, h - 1, 10, 10);
            g2.setColor(new Color(0x1E, 0x29, 0x3B));
            g2.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
            g2.dispose();

            super.paintComponent(g);

            if (unreadCount > 0) {
                Graphics2D bg = (Graphics2D) g.create();
                bg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                String label = unreadCount > 99 ? "99+" : String.valueOf(unreadCount);
                bg.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
                FontMetrics fm = bg.getFontMetrics();
                int d = Math.max(20, fm.stringWidth(label) + 10);
                int cx = w - d - 12;
                int cy = (h - 20) / 2;
                bg.setColor(NOTIFICATION_ORANGE);
                bg.fillRoundRect(cx, cy, d, 20, 20, 20);
                bg.setColor(Color.WHITE);
                int tx = cx + (d - fm.stringWidth(label)) / 2;
                int ty = cy + (20 - fm.getHeight()) / 2 + fm.getAscent();
                bg.drawString(label, tx, ty);
                bg.dispose();
            }
        }
    }

    /** Clean big action tile button that shifts to a soft blue tint when hovered. */
    private static final class TileButton extends JButton {
        private boolean hovered;

        TileButton(String text, Icon icon, boolean compact) {
            super(text, icon);
            setFont(compact ? FONT_SECTION : new Font(Font.SANS_SERIF, Font.BOLD, 15));
            setForeground(TEXT_PRIMARY);
            setOpaque(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setHorizontalAlignment(SwingConstants.LEFT);
            setIconTextGap(14);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(compact ? 14 : 20, 18, compact ? 14 : 20, 18));
            setPreferredSize(new Dimension(240, compact ? 64 : 84));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    setForeground(HOVER_BLUE_TEXT);
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    setForeground(TEXT_PRIMARY);
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            g2.setColor(hovered ? HOVER_BLUE_BG : BG_SURFACE);
            g2.fillRoundRect(0, 0, w - 1, h - 1, 12, 12);
            g2.setColor(hovered ? HOVER_BLUE_BORDER : BORDER);
            g2.setStroke(new BasicStroke(hovered ? 1.6f : 1.0f));
            g2.drawRoundRect(1, 1, w - 3, h - 3, 12, 12);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Styles an existing JButton cleanly with consistent modern visuals. */
    public static void styleButton(JButton button, Color bg, Color hoverBg, Color fg, Color borderColor,
            int padV, int padH) {
        button.setFont(FONT_BODY_BOLD);
        button.setForeground(fg);
        button.setBackground(bg);
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setBorder(new EmptyBorder(padV, padH, padV, padH));
        button.putClientProperty("fb.bg", bg);
        button.putClientProperty("fb.hover", hoverBg);
        button.putClientProperty("fb.border", borderColor);
    }

    private static JButton createStyledButton(String text, Color bg, Color hoverBg, Color fg, Color borderColor,
            int padV, int padH) {
        RoundedButton button = new RoundedButton(text, bg, hoverBg, fg, borderColor, padV, padH);
        return button;
    }

    /** Crisp anti-aliased rounded button that paints identically across OS look-and-feels. */
    private static final class RoundedButton extends JButton {
        private final Color baseBg;
        private final Color hoverBg;
        private final Color borderColor;
        private boolean hovered;

        RoundedButton(String text, Color bg, Color hoverBg, Color fg, Color borderColor, int padV, int padH) {
            super(text);
            this.baseBg = bg;
            this.hoverBg = hoverBg;
            this.borderColor = borderColor;
            setFont(FONT_BODY_BOLD);
            setForeground(fg);
            setOpaque(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(padV, padH, padV, padH));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            Color fill = !isEnabled() ? BG_SURFACE_ALT : (hovered ? hoverBg : baseBg);
            Color stroke = !isEnabled() ? BORDER : borderColor;
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, w - 1, h - 1, 10, 10);
            g2.setColor(stroke);
            g2.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // ---- Cards, Containers & Headers ----------------------------------------------------------

    public static JPanel cardPanel() {
        JPanel panel = new JPanel(new BorderLayout(12, 12));
        panel.setBackground(BG_SURFACE);
        panel.setBorder(new CompoundBorder(new LineBorder(BORDER, 1, true), new EmptyBorder(16, 18, 16, 18)));
        return panel;
    }

    public static JPanel titledCard(String title, Component body) {
        JPanel card = cardPanel();
        JLabel heading = new JLabel(title);
        heading.setFont(FONT_SECTION);
        heading.setForeground(TEXT_PRIMARY);
        heading.setBorder(new EmptyBorder(0, 0, 6, 0));
        card.add(heading, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    public static JPanel pageHeader(String title, String subtitle) {
        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setOpaque(false);
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(FONT_TITLE);
        titleLabel.setForeground(TEXT_PRIMARY);
        header.add(titleLabel);
        if (subtitle != null && !subtitle.isBlank()) {
            header.add(Box.createVerticalStrut(3));
            JLabel subLabel = new JLabel(subtitle);
            subLabel.setFont(FONT_SMALL);
            subLabel.setForeground(TEXT_MUTED);
            header.add(subLabel);
        }
        return header;
    }

    public static JPanel actionBar(Component... buttons) {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bar.setOpaque(false);
        for (Component button : buttons) {
            bar.add(button);
        }
        return bar;
    }

    public static JLabel roleBadge(String role) {
        String label = role == null ? "USER" : role.toUpperCase();
        Color bg = PRIMARY_SOFT;
        Color fg = PRIMARY_HOVER;
        if ("ADMIN".equals(label)) {
            bg = new Color(0xE0, 0xE7, 0xFF);
            fg = new Color(0x37, 0x30, 0xA3);
        } else if ("VOLUNTEER".equals(label)) {
            bg = WARNING_SOFT;
            fg = WARNING;
        } else if ("BENEFICIARY".equals(label)) {
            bg = SUCCESS_SOFT;
            fg = SUCCESS;
        } else if ("DONOR".equals(label)) {
            bg = INFO_SOFT;
            fg = INFO;
        }
        return pillBadge(label, bg, fg);
    }

    public static JLabel pillBadge(String text, Color bg, Color fg) {
        JLabel badge = new JLabel(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        badge.setFont(FONT_SMALL_BOLD);
        badge.setForeground(fg);
        badge.setBackground(bg);
        badge.setOpaque(false);
        badge.setBorder(new EmptyBorder(3, 10, 3, 10));
        return badge;
    }

    // ---- Form Controls ------------------------------------------------------------------------

    public static void styleInput(JComponent component) {
        if (component instanceof JTextField field) {
            styleTextComponent(field);
            field.setPreferredSize(new Dimension(Math.max(field.getPreferredSize().width, 180), 34));
        } else if (component instanceof JTextArea area) {
            area.setFont(FONT_BODY);
            area.setForeground(TEXT_PRIMARY);
            area.setBackground(BG_SURFACE);
            area.setMargin(new Insets(6, 8, 6, 8));
        } else if (component instanceof JComboBox<?> combo) {
            combo.setFont(FONT_BODY);
            combo.setBackground(BG_SURFACE);
            combo.setForeground(TEXT_PRIMARY);
            combo.setPreferredSize(new Dimension(Math.max(combo.getPreferredSize().width, 180), 34));
        } else if (component instanceof JSpinner spinner) {
            spinner.setFont(FONT_BODY);
            spinner.setPreferredSize(new Dimension(Math.max(spinner.getPreferredSize().width, 120), 34));
        } else if (component instanceof JCheckBox check) {
            check.setFont(FONT_BODY);
            check.setOpaque(false);
            check.setForeground(TEXT_PRIMARY);
            check.setFocusPainted(false);
        }
    }

    private static void styleTextComponent(JTextComponent field) {
        Border idle = new CompoundBorder(new LineBorder(BORDER_STRONG, 1, true), new EmptyBorder(5, 10, 5, 10));
        Border focused = new CompoundBorder(new LineBorder(PRIMARY, 2, true), new EmptyBorder(4, 9, 4, 9));
        field.setFont(FONT_BODY);
        field.setForeground(TEXT_PRIMARY);
        field.setBackground(BG_SURFACE);
        field.setBorder(idle);
        field.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                if (field.isEditable()) {
                    field.setBorder(focused);
                }
            }

            @Override
            public void focusLost(FocusEvent e) {
                field.setBorder(idle);
            }
        });
    }

    public static void styleTabs(JTabbedPane tabs) {
        tabs.setFont(FONT_BODY_BOLD);
        tabs.setBackground(BG_APP);
        tabs.setForeground(TEXT_PRIMARY);
        tabs.setBorder(BorderFactory.createEmptyBorder());
    }

    public static void styleList(JList<?> list) {
        list.setFont(FONT_BODY);
        list.setBackground(BG_SURFACE);
        list.setForeground(TEXT_PRIMARY);
        list.setFixedCellHeight(32);
        list.setSelectionBackground(PRIMARY_SOFT);
        list.setSelectionForeground(TEXT_PRIMARY);
        list.setBorder(new EmptyBorder(4, 8, 4, 8));
    }

    // ---- Tables & Scroll Panes ----------------------------------------------------------------

    public static void styleTable(JTable table) {
        table.setFont(FONT_BODY);
        table.setRowHeight(34);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(BORDER);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);
        table.setBackground(BG_SURFACE);
        table.setForeground(TEXT_PRIMARY);
        table.setSelectionBackground(PRIMARY_SOFT);
        table.setSelectionForeground(TEXT_PRIMARY);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_SMALL_BOLD);
        header.setBackground(BG_SURFACE_ALT);
        header.setForeground(TEXT_SECONDARY);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 36));
        header.setReorderingAllowed(false);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_STRONG));

        table.setDefaultRenderer(Object.class, new CleanTableCellRenderer());
        table.setDefaultRenderer(Number.class, new CleanTableCellRenderer());
    }

    public static JScrollPane scrollPane(Component view) {
        JScrollPane pane = new JScrollPane(view);
        pane.setBorder(new LineBorder(BORDER, 1, true));
        pane.getViewport().setBackground(BG_SURFACE);
        pane.getVerticalScrollBar().setUnitIncrement(16);
        return pane;
    }

    private static final class CleanTableCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, false, row, column);
            setBorder(new EmptyBorder(0, 10, 0, 10));
            setFont(FONT_BODY);
            if (isSelected) {
                setBackground(PRIMARY_SOFT);
                setForeground(TEXT_PRIMARY);
            } else {
                setBackground(row % 2 == 0 ? BG_SURFACE : BG_SURFACE_ALT);
                setForeground(TEXT_PRIMARY);
                applySemanticColor(value);
            }
            return this;
        }

        private void applySemanticColor(Object value) {
            if (value == null) {
                return;
            }
            String text = value.toString().trim().toUpperCase();
            switch (text) {
                case "APPROVED", "DELIVERED", "PAID", "ATTENDED", "YES", "READ" -> {
                    setForeground(SUCCESS);
                    setFont(FONT_BODY_BOLD);
                }
                case "CANCELLED", "REJECTED", "EXPIRED", "NO" -> {
                    setForeground(DANGER);
                    setFont(FONT_BODY_BOLD);
                }
                case "PENDING", "ASSIGNED", "PICKED_UP", "PICKED UP", "NEW", "POSTED" -> {
                    setForeground(WARNING);
                    setFont(FONT_BODY_BOLD);
                }
                case "SCHEDULED", "REGISTERED" -> {
                    setForeground(INFO);
                    setFont(FONT_BODY_BOLD);
                }
                default -> { }
            }
        }
    }

    // ---- Drawn Brand Emblem (zero external image files) ---------------------------------------

    public static Icon brandLogoIcon(int size) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(PRIMARY);
                g2.fillRoundRect(x, y, size, size, size / 3, size / 3);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(Math.max(2f, size / 14f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int pad = size / 4;
                int base = y + size - pad;
                // Bridge arch
                g2.drawArc(x + pad, y + pad, size - 2 * pad, size - 2 * pad, 0, 180);
                g2.drawLine(x + pad - 2, base - 2, x + size - pad + 2, base - 2);
                // Small leaf / heart dot above arch
                int dot = Math.max(4, size / 6);
                g2.setColor(PRIMARY_SOFT);
                g2.fillOval(x + (size - dot) / 2, y + pad / 2, dot, dot);
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    /** Small circular colored badge with a single crisp monogram or symbol for action cards. */
    public static Icon badgeIcon(String symbol, Color bg, Color fg) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(bg);
                g2.fillRoundRect(x, y, 32, 32, 10, 10);
                g2.setColor(fg);
                g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
                FontMetrics fm = g2.getFontMetrics();
                int tx = x + (32 - fm.stringWidth(symbol)) / 2;
                int ty = y + (32 - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(symbol, tx, ty);
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return 32;
            }

            @Override
            public int getIconHeight() {
                return 32;
            }
        };
    }
}
