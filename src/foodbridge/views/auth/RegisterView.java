package foodbridge.views.auth;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;

import foodbridge.controllers.AuthController;
import foodbridge.models.lookups.Area;
import foodbridge.models.users.Beneficiary;
import foodbridge.models.users.Donor;
import foodbridge.models.users.User;
import foodbridge.models.users.Volunteer;
import foodbridge.views.BackBar;
import foodbridge.views.Dialogs;
import foodbridge.views.UITheme;
import foodbridge.views.View;
import foodbridge.views.WindowManager;

/**
 * Clean modal registration dialog; talks only to AuthController.
 * Admin accounts are not created here.
 */
public class RegisterView implements View {
    private static final String DONOR = "Donor";
    private static final String VOLUNTEER = "Volunteer";
    private static final String BENEFICIARY = "Beneficiary";

    private final AuthController authController;
    private final JDialog dialog;

    private final JTextField nameField = new JTextField(22);
    private final JTextField emailField = new JTextField(22);
    private final JPasswordField passwordField = new JPasswordField(22);
    private final JPasswordField confirmField = new JPasswordField(22);
    private final JTextField phoneField = new JTextField(22);
    private final JTextField addressField = new JTextField(22);
    private final JComboBox<String> roleBox = new JComboBox<>(new String[] { DONOR, VOLUNTEER, BENEFICIARY });

    private final JComboBox<String> donorTypeBox =
            new JComboBox<>(new String[] { "Individual", "Restaurant", "Supermarket/Bakery", "Company" });
    private final JTextField organizationField = new JTextField(22);
    private final JTextField availabilityField = new JTextField(22);
    private final JComboBox<Area> areaBox = new JComboBox<>();
    private final JCheckBox transportBox = new JCheckBox("I have transport available");
    private final JSpinner householdSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 100, 1));
    private final JTextField needsField = new JTextField(22);

    public RegisterView(AuthController authController) {
        this(authController, WindowManager.getMainWindow());
    }

    public RegisterView(AuthController authController, Window owner) {
        UITheme.install();
        this.authController = authController;
        this.dialog = new JDialog(owner, "FoodBridge - Create Account", Dialog.ModalityType.APPLICATION_MODAL);

        JPanel common = formGrid();
        addRow(common, 0, "Full name", nameField);
        addRow(common, 1, "Email address", emailField);
        addRow(common, 2, "Password (min 6 chars)", passwordField);
        addRow(common, 3, "Confirm password", confirmField);
        addRow(common, 4, "Phone (optional)", phoneField);
        addRow(common, 5, "Address (optional)", addressField);
        addRow(common, 6, "Account role", roleBox);

        JPanel donorPanel = formGrid();
        addRow(donorPanel, 0, "Donor type", donorTypeBox);
        addRow(donorPanel, 1, "Organization (optional)", organizationField);

        authController.listAreas().forEach(areaBox::addItem);
        JPanel volunteerPanel = formGrid();
        addRow(volunteerPanel, 0, "Availability (e.g. weekends)", availabilityField);
        addRow(volunteerPanel, 1, "Area", areaBox);
        addRow(volunteerPanel, 2, "Transport", transportBox);

        JPanel beneficiaryPanel = formGrid();
        addRow(beneficiaryPanel, 0, "Household size", householdSpinner);
        addRow(beneficiaryPanel, 1, "Needs (optional)", needsField);

        CardLayout cards = new CardLayout();
        JPanel roleCards = new JPanel(cards);
        roleCards.setOpaque(false);
        roleCards.add(donorPanel, DONOR);
        roleCards.add(volunteerPanel, VOLUNTEER);
        roleCards.add(beneficiaryPanel, BENEFICIARY);
        roleBox.addActionListener(e -> cards.show(roleCards, (String) roleBox.getSelectedItem()));

        JPanel stack = new JPanel();
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        stack.setBackground(UITheme.BG_APP);
        stack.setBorder(new EmptyBorder(16, 20, 16, 20));
        stack.add(UITheme.titledCard("Account Information", common));
        stack.add(Box.createVerticalStrut(14));
        stack.add(UITheme.titledCard("Role Details", roleCards));

        JButton cancelButton = UITheme.secondaryButton("Cancel");
        cancelButton.addActionListener(e -> dialog.dispose());
        JButton registerButton = UITheme.primaryButton("Register");
        registerButton.addActionListener(e -> onRegister());

        JPanel footer = UITheme.actionBar(cancelButton, registerButton);
        footer.setBorder(new EmptyBorder(12, 20, 16, 20));

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UITheme.BG_APP);
        root.add(BackBar.create(dialog::dispose, "Create Account"), BorderLayout.NORTH);
        root.add(UITheme.scrollPane(stack), BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);

        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.getRootPane().setDefaultButton(registerButton);
        dialog.setContentPane(root);
        dialog.setSize(580, 680);
        dialog.setMinimumSize(new Dimension(500, 560));
        dialog.setLocationRelativeTo(owner);
    }

    @Override
    public void show() {
        dialog.setVisible(true);
    }

    private void onRegister() {
        String password = new String(passwordField.getPassword());
        if (!password.equals(new String(confirmField.getPassword()))) {
            Dialogs.error(dialog, "Cannot Register", "Passwords do not match.");
            return;
        }
        try {
            User user = buildUser();
            user.setName(nameField.getText().trim());
            user.changeEmail(emailField.getText().trim());
            user.updateContactInfo(blankToNull(phoneField.getText()), blankToNull(addressField.getText()));
            authController.register(user, password);
        } catch (RuntimeException ex) {
            Dialogs.error(dialog, "Cannot Register", ex.getMessage());
            return;
        }
        Dialogs.success(dialog, "Account Created", "Your account is ready. You can now sign in.");
        dialog.dispose();
    }

    private User buildUser() {
        String role = (String) roleBox.getSelectedItem();
        if (VOLUNTEER.equals(role)) {
            Volunteer v = new Volunteer();
            v.setAvailability(blankToNull(availabilityField.getText()));
            v.setHasTransport(transportBox.isSelected());
            v.setArea((Area) areaBox.getSelectedItem());
            return v;
        }
        if (BENEFICIARY.equals(role)) {
            Beneficiary b = new Beneficiary();
            b.setHouseholdSize((Integer) householdSpinner.getValue());
            b.updateNeeds(blankToNull(needsField.getText()));
            return b;
        }
        Donor d = new Donor();
        d.setDonorType((String) donorTypeBox.getSelectedItem());
        d.setOrganizationName(blankToNull(organizationField.getText()));
        return d;
    }

    private static JPanel formGrid() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        return panel;
    }

    private static void addRow(JPanel panel, int row, String label, Component input) {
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
        lc.insets = new Insets(5, 0, 5, 14);
        panel.add(lbl, lc);

        GridBagConstraints ic = new GridBagConstraints();
        ic.gridx = 1;
        ic.gridy = row;
        ic.weightx = 1.0;
        ic.fill = GridBagConstraints.HORIZONTAL;
        ic.insets = new Insets(5, 0, 5, 0);
        panel.add(input, ic);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
