package foodbridge.views.volunteer;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.function.Supplier;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;

import foodbridge.controllers.EventController;
import foodbridge.controllers.NotificationController;
import foodbridge.controllers.PickupController;
import foodbridge.controllers.VolunteerController;
import foodbridge.models.operations.Notification;
import foodbridge.models.users.Volunteer;
import foodbridge.views.BackBar;
import foodbridge.views.SwingSupport;
import foodbridge.views.UITheme;
import foodbridge.views.View;
import foodbridge.views.WindowManager;
import foodbridge.views.auth.NotificationsView;

/**
 * Volunteer dashboard; opens volunteer sub-screens via WindowManager with clean blue-hover tiles
 * and an orange unread badge on Notifications.
 */
public class VolunteerPanelView implements View {
    private final int volunteerId;
    private final VolunteerController volunteerController;
    private final NotificationController notificationController;
    private final JFrame frame = new JFrame("FoodBridge - Volunteer Panel");
    private final JLabel summary = UITheme.pillBadge("0.00 total hours", UITheme.PRIMARY_SOFT, UITheme.PRIMARY_HOVER);
    private int unreadCount;
    private final JButton notificationsBtn;

    public VolunteerPanelView(int volunteerId, VolunteerController volunteerController,
            PickupController pickupController, EventController eventController,
            NotificationController notificationController) {
        UITheme.install();
        this.volunteerId = volunteerId;
        this.volunteerController = volunteerController;
        this.notificationController = notificationController;

        JPanel grid = new JPanel(new GridLayout(0, 2, 14, 14));
        grid.setOpaque(false);
        grid.add(tile("P", UITheme.INFO_SOFT, UITheme.INFO, "My Profile", "vol-profile",
                () -> new VolunteerProfileView(volunteerId, volunteerController)));
        grid.add(tile("T", UITheme.WARNING_SOFT, UITheme.WARNING, "Pickup Tasks", "vol-pickups",
                () -> new PickupTasksView(volunteerId, pickupController)));
        grid.add(tile("E", UITheme.PRIMARY_SOFT, UITheme.PRIMARY_HOVER, "Events", "vol-events",
                () -> new EventRegistrationView(volunteerId, eventController, volunteerController)));
        grid.add(tile("C", UITheme.SUCCESS_SOFT, UITheme.SUCCESS, "Hours & Certificates", "vol-hours",
                () -> new HoursCertificateView(volunteerId, volunteerController)));

        notificationsBtn = new JButton("Notifications",
                UITheme.badgeIcon("N", new Color(0xED, 0xE9, 0xFE), new Color(0x5B, 0x21, 0xB6))) {
            private boolean hovered;
            {
                setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
                setForeground(UITheme.TEXT_PRIMARY);
                setOpaque(false);
                setContentAreaFilled(false);
                setFocusPainted(false);
                setHorizontalAlignment(LEFT);
                setIconTextGap(14);
                setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
                setBorder(new EmptyBorder(20, 18, 20, 44));
                addMouseListener(new java.awt.event.MouseAdapter() {
                    @Override
                    public void mouseEntered(java.awt.event.MouseEvent e) {
                        hovered = true;
                        setForeground(UITheme.HOVER_BLUE_TEXT);
                        repaint();
                    }

                    @Override
                    public void mouseExited(java.awt.event.MouseEvent e) {
                        hovered = false;
                        setForeground(UITheme.TEXT_PRIMARY);
                        repaint();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(hovered ? UITheme.HOVER_BLUE_BG : UITheme.BG_SURFACE);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.setColor(hovered ? UITheme.HOVER_BLUE_BORDER : UITheme.BORDER);
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 12, 12);
                g2.dispose();
                super.paintComponent(g);

                if (unreadCount > 0) {
                    Graphics2D bg = (Graphics2D) g.create();
                    bg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    String label = unreadCount > 99 ? "99+" : String.valueOf(unreadCount);
                    bg.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
                    FontMetrics fm = bg.getFontMetrics();
                    int d = Math.max(24, fm.stringWidth(label) + 12);
                    int cx = getWidth() - d - 16;
                    int cy = (getHeight() - 24) / 2;
                    bg.setColor(UITheme.NOTIFICATION_ORANGE);
                    bg.fillRoundRect(cx, cy, d, 24, 24, 24);
                    bg.setColor(Color.WHITE);
                    int tx = cx + (d - fm.stringWidth(label)) / 2;
                    int ty = cy + (24 - fm.getHeight()) / 2 + fm.getAscent();
                    bg.drawString(label, tx, ty);
                    bg.dispose();
                }
            }
        };
        notificationsBtn.addActionListener(e -> WindowManager.openSingleton("vol-notes",
                () -> new NotificationsView(volunteerId, notificationController)));
        grid.add(notificationsBtn);

        JPanel body = new JPanel(new BorderLayout(14, 14));
        body.setBackground(UITheme.BG_APP);
        body.setBorder(new EmptyBorder(22, 24, 22, 24));
        body.add(grid, BorderLayout.NORTH);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UITheme.BG_APP);
        root.add(BackBar.create(frame::dispose, "Volunteer Panel", summary), BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);

        frame.addWindowFocusListener(new WindowAdapter() {
            @Override
            public void windowGainedFocus(WindowEvent e) {
                refresh();
            }
        });
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(root);
        refresh();
        WindowManager.positionWindow(frame, 760, 480, 640, 400);
    }

    @Override
    public void show() {
        WindowManager.bringToFront(frame);
        refresh();
    }

    private JButton tile(String symbol, Color bg, Color fg, String label, String key, Supplier<View> screen) {
        JButton button = UITheme.tileButton(label, UITheme.badgeIcon(symbol, bg, fg), false);
        button.addActionListener(e -> WindowManager.openSingleton(key, screen));
        return button;
    }

    private void refresh() {
        new SwingWorker<Integer, Void>() {
            private Volunteer volunteer;

            @Override
            protected Integer doInBackground() {
                volunteer = volunteerController.getVolunteer(volunteerId);
                int unread = 0;
                for (Notification n : notificationController.listForUser(volunteerId)) {
                    if (!n.isRead()) {
                        unread++;
                    }
                }
                return unread;
            }

            @Override
            protected void done() {
                try {
                    if (frame.isDisplayable()) {
                        unreadCount = get();
                        summary.setText(String.format("%s  •  %.2f total hours",
                                volunteer.getName(), volunteer.getTotalHours()));
                        notificationsBtn.repaint();
                    }
                } catch (Exception e) {
                    SwingSupport.attempt(frame, () -> {
                        throw new IllegalStateException("Could not load the volunteer panel.", e);
                    });
                }
            }
        }.execute();
    }
}
