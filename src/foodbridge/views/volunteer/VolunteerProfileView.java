package foodbridge.views.volunteer;

import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

import foodbridge.controllers.VolunteerController;
import foodbridge.models.lookups.Area;
import foodbridge.models.users.Volunteer;
import foodbridge.views.BackBar;
import foodbridge.views.Dialogs;
import foodbridge.views.SwingSupport;
import foodbridge.views.UITheme;
import foodbridge.views.View;
import foodbridge.views.WindowManager;

/**
 * Volunteer profile editor; talks only to VolunteerController.
 */
public class VolunteerProfileView implements View {
    private final int volunteerId;
    private final VolunteerController volunteerController;
    private final JFrame frame = new JFrame("FoodBridge - My Profile");
    private final JTextField availabilityField = new JTextField(28);
    private final JComboBox<Area> areaBox = new JComboBox<>();
    private final JCheckBox transportBox = new JCheckBox("I have transport available");
    private final JTextField skillsField = new JTextField(28);
    private final JTextField preferencesField = new JTextField(28);

    public VolunteerProfileView(int volunteerId, VolunteerController volunteerController) {
        UITheme.install();
        this.volunteerId = volunteerId;
        this.volunteerController = volunteerController;

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        addRow(form, 0, "Availability (e.g. weekends)", availabilityField);
        addRow(form, 1, "Area", areaBox);
        addRow(form, 2, "Transport", transportBox);
        addRow(form, 3, "Skills (comma-separated)", skillsField);
        addRow(form, 4, "Preferences (Pickup or event types)", preferencesField);

        JButton saveButton = UITheme.primaryButton("Save");
        saveButton.addActionListener(e -> save());

        JPanel card = UITheme.titledCard("Volunteer Profile & Skills", form);
        card.add(UITheme.actionBar(saveButton), BorderLayout.SOUTH);

        JPanel body = new JPanel(new BorderLayout());
        body.setBackground(UITheme.BG_APP);
        body.setBorder(new EmptyBorder(18, 22, 18, 22));
        body.add(card, BorderLayout.NORTH);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UITheme.BG_APP);
        root.add(BackBar.create(frame::dispose, "Volunteer Profile"), BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);

        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(root);
        WindowManager.positionWindow(frame, 680, 440, 560, 380);
    }

    @Override
    public void show() {
        SwingSupport.attempt(frame, () -> {
            load();
            WindowManager.bringToFront(frame);
        });
    }

    private static void addRow(JPanel panel, int row, String label, JComponent input) {
        UITheme.styleInput(input);
        JLabel lbl = new JLabel(label);
        lbl.setFont(UITheme.FONT_BODY_BOLD);
        lbl.setForeground(UITheme.TEXT_SECONDARY);

        GridBagConstraints lc = new GridBagConstraints();
        lc.gridx = 0;
        lc.gridy = row;
        lc.anchor = GridBagConstraints.WEST;
        lc.insets = new Insets(6, 0, 6, 14);
        panel.add(lbl, lc);

        GridBagConstraints ic = new GridBagConstraints();
        ic.gridx = 1;
        ic.gridy = row;
        ic.weightx = 1.0;
        ic.fill = GridBagConstraints.HORIZONTAL;
        ic.insets = new Insets(6, 0, 6, 0);
        panel.add(input, ic);
    }

    private void load() {
        Volunteer volunteer = volunteerController.getVolunteer(volunteerId);
        areaBox.removeAllItems();
        volunteerController.listAreas().forEach(areaBox::addItem);
        if (volunteer.getArea() != null) {
            for (int i = 0; i < areaBox.getItemCount(); i++) {
                if (areaBox.getItemAt(i).getId() == volunteer.getArea().getId()) {
                    areaBox.setSelectedIndex(i);
                }
            }
        }
        availabilityField.setText(SwingSupport.orEmpty(volunteer.getAvailability()));
        transportBox.setSelected(volunteer.hasTransport());
        skillsField.setText(String.join(", ", volunteer.getSkills()));
        preferencesField.setText(String.join(", ", volunteer.getPreferences()));
    }

    private void save() {
        SwingSupport.attempt(frame, () -> {
            volunteerController.updateProfile(volunteerId, availabilityField.getText().trim(), transportBox.isSelected(),
                    areaBox.getSelectedItem() == null ? null : ((Area) areaBox.getSelectedItem()).getId(),
                    SwingSupport.splitValues(skillsField.getText()), SwingSupport.splitValues(preferencesField.getText()));
            load();
            Dialogs.success(frame, "Profile Saved", "Your volunteer profile has been updated.");
        });
    }
}
