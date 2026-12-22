package foodbridge.views;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingWorker;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;

import foodbridge.controllers.AdminController;
import foodbridge.controllers.AuthController;
import foodbridge.controllers.BeneficiaryController;
import foodbridge.controllers.DonationController;
import foodbridge.controllers.EventController;
import foodbridge.controllers.LookupController;
import foodbridge.controllers.NotificationController;
import foodbridge.controllers.PickupController;
import foodbridge.controllers.ReportController;
import foodbridge.controllers.UserController;
import foodbridge.controllers.VolunteerController;
import foodbridge.models.operations.Notification;
import foodbridge.models.users.Admin;
import foodbridge.models.users.Beneficiary;
import foodbridge.models.users.Donor;
import foodbridge.models.users.User;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.command.CommandInvoker;
import foodbridge.views.admin.AdminPermissionsView;
import foodbridge.views.admin.AuditLogView;
import foodbridge.views.admin.BroadcastView;
import foodbridge.views.admin.ImpactReportView;
import foodbridge.views.admin.ManageBeneficiariesView;
import foodbridge.views.admin.ManageDonationsView;
import foodbridge.views.admin.ManageEventsView;
import foodbridge.views.admin.ManageUsersView;
import foodbridge.views.admin.VolunteerAssignmentView;
import foodbridge.views.auth.LoginView;
import foodbridge.views.auth.NotificationsView;
import foodbridge.views.auth.ProfileView;
import foodbridge.views.beneficiary.BeneficiaryProfileView;
import foodbridge.views.beneficiary.DonationRequestView;
import foodbridge.views.beneficiary.ReceivedDistributionsView;
import foodbridge.views.donor.AddDonationView;
import foodbridge.views.donor.PayDonationView;
import foodbridge.views.lookups.AreaView;
import foodbridge.views.lookups.DonationStatusView;
import foodbridge.views.lookups.EventTypeView;
import foodbridge.views.lookups.FoodCategoryView;
import foodbridge.views.lookups.UnitView;
import foodbridge.views.volunteer.VolunteerPanelView;

/**
 * Main post-login desktop workspace with sidebar profile navigation, live unread notification
 * badge, and clean big action tiles with blue hover highlight.
 */
public class HomeView implements View {
    private final JFrame frame = new JFrame("FoodBridge - Home");
    private final int userId;
    private final NotificationController notificationController;
    private final UITheme.BadgeSidebarButton notificationsBtn;

    public HomeView(User user, AuthController authController, LoginView loginView) {
        UITheme.install();
        this.userId = user.getId();
        this.notificationController = new NotificationController(authController);

        // ---- Left Sidebar ---------------------------------------------------------------------
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(UITheme.BG_SIDEBAR);
        sidebar.setPreferredSize(new Dimension(250, 680));
        sidebar.setBorder(new EmptyBorder(24, 18, 20, 18));

        JPanel brandRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brandRow.setOpaque(false);
        brandRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        brandRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        brandRow.add(new JLabel(UITheme.brandLogoIcon(34)));
        JLabel brandName = new JLabel("FoodBridge");
        brandName.setFont(UITheme.FONT_TITLE);
        brandName.setForeground(UITheme.TEXT_ON_DARK);
        brandRow.add(brandName);

        JPanel profileCard = new JPanel();
        profileCard.setLayout(new BoxLayout(profileCard, BoxLayout.Y_AXIS));
        profileCard.setBackground(UITheme.BG_SIDEBAR_HOVER);
        profileCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        profileCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 108));
        profileCard.setBorder(new CompoundBorder(
                new LineBorder(new Color(0x33, 0x41, 0x55), 1, true),
                new EmptyBorder(12, 14, 12, 14)));

        JLabel nameLbl = new JLabel(user.getName());
        nameLbl.setFont(UITheme.FONT_SECTION);
        nameLbl.setForeground(UITheme.TEXT_ON_DARK);
        nameLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel emailLbl = new JLabel(user.getEmail() == null ? "" : user.getEmail());
        emailLbl.setFont(UITheme.FONT_SMALL);
        emailLbl.setForeground(UITheme.TEXT_ON_DARK_MUTED);
        emailLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel roleBadge = UITheme.roleBadge(user.getClass().getSimpleName());
        roleBadge.setAlignmentX(Component.LEFT_ALIGNMENT);

        profileCard.add(nameLbl);
        profileCard.add(Box.createVerticalStrut(3));
        profileCard.add(emailLbl);
        profileCard.add(Box.createVerticalStrut(10));
        profileCard.add(roleBadge);

        JLabel accountLabel = new JLabel("ACCOUNT");
        accountLabel.setFont(UITheme.FONT_SMALL_BOLD);
        accountLabel.setForeground(UITheme.TEXT_ON_DARK_MUTED);
        accountLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        accountLabel.setBorder(new EmptyBorder(0, 6, 4, 0));

        notificationsBtn = UITheme.notificationSidebarButton("Notifications");
        notificationsBtn.addActionListener(e -> openModule("Notifications",
                () -> new NotificationsView(user.getId(), notificationController)));

        JButton contactBtn = UITheme.sidebarButton("Contact details", false);
        contactBtn.addActionListener(e -> openModule("Contact details",
                () -> new ProfileView(new UserController(authController), user)));

        JButton logoutBtn = UITheme.sidebarButton("Logout", true);
        logoutBtn.addActionListener(e -> {
            authController.logout();
            WindowManager.closeAllSessions(null);
            loginView.show();
        });

        sidebar.add(brandRow);
        sidebar.add(Box.createVerticalStrut(22));
        sidebar.add(profileCard);
        sidebar.add(Box.createVerticalStrut(24));
        sidebar.add(accountLabel);
        sidebar.add(Box.createVerticalStrut(6));
        sidebar.add(notificationsBtn);
        sidebar.add(Box.createVerticalStrut(6));
        sidebar.add(contactBtn);
        sidebar.add(Box.createVerticalGlue());
        sidebar.add(logoutBtn);

        // ---- Main Workspace Canvas ------------------------------------------------------------
        JPanel workspace = new JPanel();
        workspace.setLayout(new BoxLayout(workspace, BoxLayout.Y_AXIS));
        workspace.setBackground(UITheme.BG_APP);
        workspace.setBorder(new EmptyBorder(26, 28, 28, 28));

        JPanel header = UITheme.pageHeader(
                "Welcome, " + user.getName(),
                roleSubtitle(user));
        header.setAlignmentX(Component.LEFT_ALIGNMENT);
        workspace.add(header);
        workspace.add(Box.createVerticalStrut(22));

        if (user instanceof Volunteer) {
            JPanel volGrid = cardsGrid(2);
            volGrid.add(dialogTile("V", UITheme.WARNING_SOFT, UITheme.WARNING, "Volunteer panel", false,
                    () -> WindowManager.openSingleton("volunteer-panel",
                            () -> new VolunteerPanelView(user.getId(), new VolunteerController(authController),
                                    new PickupController(authController), new EventController(authController),
                                    notificationController))));
            workspace.add(section("Volunteer Workspace", volGrid));
            workspace.add(Box.createVerticalStrut(20));
        }

        if (user instanceof Donor || user instanceof Volunteer) {
            Donor donor = asDonor(user);
            DonationController donations = new DonationController();
            JPanel donGrid = cardsGrid(2);
            donGrid.add(dialogTile("+", UITheme.PRIMARY_SOFT, UITheme.PRIMARY_HOVER, "Add donation", false,
                    () -> new AddDonationView(donations, donor).show()));
            donGrid.add(dialogTile("$", UITheme.INFO_SOFT, UITheme.INFO, "My donations (pay / cancel)", false,
                    () -> new PayDonationView(donations, donor).show()));
            workspace.add(section("Donations", donGrid));
            workspace.add(Box.createVerticalStrut(20));
        }

        if (user instanceof Beneficiary) {
            BeneficiaryController beneficiaries = new BeneficiaryController(authController);
            JPanel benGrid = cardsGrid(3);
            benGrid.add(moduleTile("P", UITheme.SUCCESS_SOFT, UITheme.SUCCESS, "My profile", false,
                    () -> new BeneficiaryProfileView(beneficiaries)));
            benGrid.add(moduleTile("R", UITheme.PRIMARY_SOFT, UITheme.PRIMARY_HOVER, "My requests", false,
                    () -> new DonationRequestView(beneficiaries)));
            benGrid.add(moduleTile("D", UITheme.INFO_SOFT, UITheme.INFO, "Received distributions", false,
                    () -> new ReceivedDistributionsView(beneficiaries)));
            workspace.add(section("Beneficiary Services", benGrid));
            workspace.add(Box.createVerticalStrut(20));
        }

        if (user instanceof Admin admin) {
            BeneficiaryController beneficiaries = new BeneficiaryController(authController);
            LookupController lookups = new LookupController(authController);
            CommandInvoker commandInvoker = new CommandInvoker(authController);

            JPanel coreGrid = cardsGrid(3);
            coreGrid.add(moduleTile("U", UITheme.INFO_SOFT, UITheme.INFO, "Manage users", false,
                    () -> new ManageUsersView(new UserController(authController), user.getId(), commandInvoker)));
            coreGrid.add(moduleTile("E", UITheme.PRIMARY_SOFT, UITheme.PRIMARY_HOVER, "Manage events", false,
                    () -> new ManageEventsView(new EventController(authController), commandInvoker)));
            coreGrid.add(dialogTile("V", UITheme.WARNING_SOFT, UITheme.WARNING, "Assign volunteers", false,
                    () -> WindowManager.openSingleton("assign-volunteers",
<<<<<<< HEAD
                            () -> new VolunteerAssignmentView(new VolunteerController(),
=======
                            () -> new VolunteerAssignmentView(new VolunteerController(authController),
>>>>>>> origin/Merged
                                    new PickupController(authController),
                                    new EventController(authController), commandInvoker))));
            coreGrid.add(moduleTile("D", UITheme.WARNING_SOFT, UITheme.WARNING, "Manage donations", false,
                    () -> new ManageDonationsView(new DonationController(authController))));
            coreGrid.add(moduleTile("B", UITheme.SUCCESS_SOFT, UITheme.SUCCESS, "Manage beneficiaries", false,
                    () -> new ManageBeneficiariesView(beneficiaries, commandInvoker)));
            coreGrid.add(moduleTile("I", new Color(0xED, 0xE9, 0xFE), new Color(0x5B, 0x21, 0xB6), "Impact reports", false,
                    () -> new ImpactReportView(new ReportController(authController))));
            coreGrid.add(moduleTile("C", UITheme.INFO_SOFT, UITheme.INFO, "Broadcasts", false,
                    () -> new BroadcastView(user.getId(), notificationController)));
            coreGrid.add(moduleTile("K", UITheme.DANGER_SOFT, UITheme.DANGER, "My permissions", false,
                    () -> new AdminPermissionsView(new AdminController(authController), admin, commandInvoker)));
            coreGrid.add(moduleTile("H", new Color(0xE0, 0xE7, 0xFF), new Color(0x37, 0x30, 0xA3), "Audit log & Undo", false,
                    () -> new AuditLogView(commandInvoker)));
            workspace.add(section("Core Administration", coreGrid));
            workspace.add(Box.createVerticalStrut(24));

            JPanel lookupGrid = cardsGrid(3);
            lookupGrid.add(moduleTile("A", UITheme.BG_SURFACE_ALT, UITheme.TEXT_SECONDARY, "Areas", true,
                    () -> new AreaView(lookups)));
            lookupGrid.add(dialogTile("S", UITheme.BG_SURFACE_ALT, UITheme.TEXT_SECONDARY, "Donation statuses", true,
                    () -> new DonationStatusView(lookups).show()));
            lookupGrid.add(dialogTile("T", UITheme.BG_SURFACE_ALT, UITheme.TEXT_SECONDARY, "Event types", true,
                    () -> new EventTypeView(lookups).show()));
            lookupGrid.add(dialogTile("F", UITheme.BG_SURFACE_ALT, UITheme.TEXT_SECONDARY, "Food categories", true,
                    () -> new FoodCategoryView(lookups).show()));
            lookupGrid.add(dialogTile("M", UITheme.BG_SURFACE_ALT, UITheme.TEXT_SECONDARY, "Units", true,
                    () -> new UnitView(lookups).show()));
            workspace.add(section("Lookup Tables", lookupGrid));
        }

        workspace.add(Box.createVerticalGlue());

        JScrollPane scroll = new JScrollPane(workspace);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(UITheme.BG_APP);
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        JPanel root = new JPanel(new BorderLayout());
        root.add(sidebar, BorderLayout.WEST);
        root.add(scroll, BorderLayout.CENTER);

        frame.addWindowFocusListener(new WindowAdapter() {
            @Override
            public void windowGainedFocus(WindowEvent e) {
                refreshUnreadCount();
            }
        });

        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setContentPane(root);
        frame.setSize(1080, 680);
        frame.setMinimumSize(new Dimension(860, 540));
        frame.setLocationRelativeTo(null);
    }

    @Override
    public void show() {
        WindowManager.setMainWindow(frame);
        WindowManager.bringToFront(frame);
        refreshUnreadCount();
    }

    /** Loads unread notification count asynchronously so the orange badge stays live without blocking the UI. */
    private void refreshUnreadCount() {
        if (userId <= 0) {
            return;
        }
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() {
                int unread = 0;
                for (Notification n : notificationController.listForUser(userId)) {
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
                        notificationsBtn.setUnreadCount(get());
                    }
                } catch (Exception ignored) {
                    // Keep badge quiet if DB is temporarily unreachable.
                }
            }
        }.execute();
    }

    private static String roleSubtitle(User user) {
        if (user instanceof Admin) {
            return "Administrator workspace";
        }
        if (user instanceof Volunteer) {
            return "Volunteer workspace";
        }
        if (user instanceof Beneficiary) {
            return "Beneficiary workspace";
        }
        return "Donor workspace";
    }

    private JPanel section(String title, JPanel grid) {
        JPanel wrapper = new JPanel(new BorderLayout(0, 12));
        wrapper.setOpaque(false);
        wrapper.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel label = new JLabel(title);
        label.setFont(UITheme.FONT_SECTION);
        label.setForeground(UITheme.TEXT_SECONDARY);
        wrapper.add(label, BorderLayout.NORTH);
        wrapper.add(grid, BorderLayout.CENTER);
        return wrapper;
    }

    private JPanel cardsGrid(int cols) {
        JPanel grid = new JPanel(new GridLayout(0, cols, 14, 14));
        grid.setOpaque(false);
        return grid;
    }

    private JButton moduleTile(String symbol, Color iconBg, Color iconFg, String title, boolean compact,
            Supplier<ModuleView> create) {
        JButton button = UITheme.tileButton(title, UITheme.badgeIcon(symbol, iconBg, iconFg), compact);
        button.addActionListener(e -> openModule(title, create));
        return button;
    }

    private JButton dialogTile(String symbol, Color iconBg, Color iconFg, String title, boolean compact,
            Runnable open) {
        JButton button = UITheme.tileButton(title, UITheme.badgeIcon(symbol, iconBg, iconFg), compact);
        button.addActionListener(e -> {
            try {
                open.run();
            } catch (RuntimeException ex) {
                Dialogs.error(frame, ex);
            }
        });
        return button;
    }

    private Donor asDonor(User user) {
        if (user instanceof Donor donor) {
            return donor;
        }
        Donor donor = new Donor();
        donor.setId(user.getId());
        donor.setName(user.getName());
        donor.setArea(user.getArea());
        return donor;
    }

    private void openModule(String key, Supplier<ModuleView> create) {
        try {
            WindowManager.openModule(key, create, () -> {
                WindowManager.bringToFront(frame);
                refreshUnreadCount();
            });
        } catch (RuntimeException ex) {
            Dialogs.error(frame, ex);
        }
    }
}
