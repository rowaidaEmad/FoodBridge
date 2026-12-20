package foodbridge.views.auth;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

import foodbridge.controllers.AuthController;
import foodbridge.models.users.User;
import foodbridge.views.Dialogs;
import foodbridge.views.HomeView;
import foodbridge.views.UITheme;
import foodbridge.views.View;
import foodbridge.views.WindowManager;

/**
 * Modern split-panel login screen; talks only to AuthController.
 */
public class LoginView implements View {
    private final AuthController authController;
    private final JFrame frame = new JFrame("FoodBridge - Login");
    private final JTextField emailField = new JTextField(24);
    private final JPasswordField passwordField = new JPasswordField(24);

    public LoginView(AuthController authController) {
        UITheme.install();
        this.authController = authController;

        UITheme.styleInput(emailField);
        UITheme.styleInput(passwordField);

        // Left brand panel
        JPanel brand = new JPanel();
        brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));
        brand.setBackground(UITheme.BG_SIDEBAR);
        brand.setPreferredSize(new Dimension(340, 520));
        brand.setBorder(new EmptyBorder(48, 36, 48, 36));

        JLabel logo = new JLabel(UITheme.brandLogoIcon(52));
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel appTitle = new JLabel("FoodBridge");
        appTitle.setFont(UITheme.FONT_HERO);
        appTitle.setForeground(UITheme.TEXT_ON_DARK);
        appTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel tagline = new JLabel("<html><body style='width:240px;'>Connecting surplus food and community generosity with households in need.</body></html>");
        tagline.setFont(UITheme.FONT_BODY);
        tagline.setForeground(UITheme.TEXT_ON_DARK_MUTED);
        tagline.setAlignmentX(Component.LEFT_ALIGNMENT);

        brand.add(logo);
        brand.add(Box.createVerticalStrut(18));
        brand.add(appTitle);
        brand.add(Box.createVerticalStrut(10));
        brand.add(tagline);
        brand.add(Box.createVerticalStrut(32));
        brand.add(featureBullet("Donations & Receipts", "Track food & money contributions"));
        brand.add(Box.createVerticalStrut(14));
        brand.add(featureBullet("Volunteer Dispatch", "Pickup tasks, events & certificates"));
        brand.add(Box.createVerticalStrut(14));
        brand.add(featureBullet("Beneficiary Impact", "Requests, deliveries & reporting"));
        brand.add(Box.createVerticalGlue());

        // Right login form card
        JPanel formCard = UITheme.cardPanel();
        formCard.setLayout(new GridBagLayout());
        formCard.setPreferredSize(new Dimension(390, 360));
        formCard.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                new javax.swing.border.LineBorder(UITheme.BORDER, 1, true),
                new EmptyBorder(28, 30, 28, 30)));

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.weightx = 1.0;

        JLabel heading = new JLabel("Sign in to your account");
        heading.setFont(UITheme.FONT_TITLE);
        heading.setForeground(UITheme.TEXT_PRIMARY);
        gc.gridy = 0;
        gc.insets = new Insets(0, 0, 4, 0);
        formCard.add(heading, gc);

        JLabel sub = new JLabel("Enter your credentials to open your FoodBridge workspace.");
        sub.setFont(UITheme.FONT_SMALL);
        sub.setForeground(UITheme.TEXT_MUTED);
        gc.gridy = 1;
        gc.insets = new Insets(0, 0, 22, 0);
        formCard.add(sub, gc);

        JLabel emailLbl = new JLabel("Email address");
        emailLbl.setFont(UITheme.FONT_BODY_BOLD);
        emailLbl.setForeground(UITheme.TEXT_SECONDARY);
        gc.gridy = 2;
        gc.insets = new Insets(0, 0, 6, 0);
        formCard.add(emailLbl, gc);

        gc.gridy = 3;
        gc.insets = new Insets(0, 0, 14, 0);
        formCard.add(emailField, gc);

        JLabel passLbl = new JLabel("Password");
        passLbl.setFont(UITheme.FONT_BODY_BOLD);
        passLbl.setForeground(UITheme.TEXT_SECONDARY);
        gc.gridy = 4;
        gc.insets = new Insets(0, 0, 6, 0);
        formCard.add(passLbl, gc);

        gc.gridy = 5;
        gc.insets = new Insets(0, 0, 22, 0);
        formCard.add(passwordField, gc);

        JButton loginButton = UITheme.primaryButton("Login");
        loginButton.addActionListener(e -> onLogin());
        gc.gridy = 6;
        gc.insets = new Insets(0, 0, 10, 0);
        formCard.add(loginButton, gc);

        JButton registerButton = UITheme.secondaryButton("Create account");
        registerButton.addActionListener(e -> new RegisterView(authController, frame).show());
        gc.gridy = 7;
        gc.insets = new Insets(0, 0, 0, 0);
        formCard.add(registerButton, gc);

        JPanel rightWrap = new JPanel(new GridBagLayout());
        rightWrap.setBackground(UITheme.BG_APP);
        rightWrap.setBorder(new EmptyBorder(24, 24, 24, 24));
        rightWrap.add(formCard);

        JPanel root = new JPanel(new BorderLayout());
        root.add(brand, BorderLayout.WEST);
        root.add(rightWrap, BorderLayout.CENTER);

        frame.getRootPane().setDefaultButton(loginButton);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setContentPane(root);
        frame.setSize(880, 540);
        frame.setMinimumSize(new Dimension(760, 480));
        frame.setLocationRelativeTo(null);
    }

    private JPanel featureBullet(String title, String desc) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel t = new JLabel("•  " + title);
        t.setFont(UITheme.FONT_BODY_BOLD);
        t.setForeground(UITheme.PRIMARY_SOFT);
        JLabel d = new JLabel("    " + desc);
        d.setFont(UITheme.FONT_SMALL);
        d.setForeground(UITheme.TEXT_ON_DARK_MUTED);
        p.add(t);
        p.add(Box.createVerticalStrut(2));
        p.add(d);
        return p;
    }

    @Override
    public void show() {
        passwordField.setText("");
        WindowManager.setMainWindow(frame);
        WindowManager.bringToFront(frame);
        emailField.requestFocusInWindow();
    }

    private void onLogin() {
        User user;
        try {
            user = authController.login(emailField.getText(), new String(passwordField.getPassword()));
        } catch (RuntimeException ex) {
            Dialogs.error(frame, "Login Failed", ex.getMessage());
            return;
        }
        frame.setVisible(false);
        new HomeView(user, authController, this).show();
    }
}
