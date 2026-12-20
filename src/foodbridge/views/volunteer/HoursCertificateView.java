package foodbridge.views.volunteer;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

import foodbridge.controllers.VolunteerController;
import foodbridge.views.BackBar;
import foodbridge.views.Dialogs;
import foodbridge.views.SwingSupport;
import foodbridge.views.UITheme;
import foodbridge.views.View;
import foodbridge.views.WindowManager;

/**
 * Volunteer hours log & certificate generator; talks only to VolunteerController.
 */
public class HoursCertificateView implements View {
    private final int volunteerId;
    private final VolunteerController volunteerController;
    private final JFrame frame = new JFrame("FoodBridge - Hours & Certificates");
    private final JLabel totalLabel = UITheme.pillBadge("Total hours: 0.00", UITheme.PRIMARY_SOFT, UITheme.PRIMARY_HOVER);
    private final JTable hoursTable = SwingSupport.readOnlyTable("Date", "Hours", "Source", "Note");
    private final JTextField hoursField = new JTextField(6);
    private final JTextField noteField = new JTextField(22);

    public HoursCertificateView(int volunteerId, VolunteerController volunteerController) {
        UITheme.install();
        this.volunteerId = volunteerId;
        this.volunteerController = volunteerController;

        UITheme.styleInput(hoursField);
        UITheme.styleInput(noteField);

        JPanel body = new JPanel(new BorderLayout(14, 14));
        body.setBackground(UITheme.BG_APP);
        body.setBorder(new EmptyBorder(18, 22, 18, 22));
        body.add(UITheme.titledCard("Logged Hours History", UITheme.scrollPane(hoursTable)), BorderLayout.CENTER);
        body.add(actionsCard(), BorderLayout.SOUTH);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UITheme.BG_APP);
        root.add(BackBar.create(frame::dispose, "Hours & Certificates", totalLabel), BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);

        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(root);
        WindowManager.positionWindow(frame, 880, 560, 720, 440);
    }

    @Override
    public void show() {
        SwingSupport.attempt(frame, () -> {
            refresh();
            WindowManager.bringToFront(frame);
        });
    }

    private JPanel actionsCard() {
        JButton logButton = UITheme.primaryButton("Log Hours");
        logButton.addActionListener(e -> logHours());
        JButton certificateButton = UITheme.secondaryButton("Get Certificate");
        certificateButton.addActionListener(e -> showCertificate());

        JPanel inputs = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        inputs.setOpaque(false);
        JLabel hLbl = new JLabel("Hours:");
        hLbl.setFont(UITheme.FONT_BODY_BOLD);
        JLabel nLbl = new JLabel("Note:");
        nLbl.setFont(UITheme.FONT_BODY_BOLD);
        inputs.add(hLbl);
        inputs.add(hoursField);
        inputs.add(nLbl);
        inputs.add(noteField);

        JPanel bar = new JPanel(new BorderLayout(10, 0));
        bar.setOpaque(false);
        bar.add(inputs, BorderLayout.WEST);
        bar.add(UITheme.actionBar(certificateButton, logButton), BorderLayout.EAST);
        return UITheme.titledCard("Log Manual Hours or Request Certificate", bar);
    }

    private void logHours() {
        SwingSupport.attempt(frame, () -> {
            volunteerController.logHours(volunteerId, SwingSupport.parseHours(hoursField.getText()), noteField.getText().trim());
            hoursField.setText("");
            noteField.setText("");
            refresh();
            Dialogs.success(frame, "Hours Logged", "Your volunteer hours were recorded.");
        });
    }

    private void showCertificate() {
        SwingSupport.attempt(frame, () -> {
            String certText = volunteerController.requestCertificate(volunteerId);
            Dialogs.textPreview(frame, "Volunteer Certificate", certText, "Save to File", this::saveCertificate);
        });
    }

    private void saveCertificate(String text) {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            Files.writeString(chooser.getSelectedFile().toPath(), text);
            Dialogs.success(frame, "Saved", "Certificate saved to " + chooser.getSelectedFile().getName());
        } catch (IOException e) {
            Dialogs.error(frame, "Could Not Save", e.getMessage());
        }
    }

    private void refresh() {
        totalLabel.setText(String.format("Total hours: %.2f", volunteerController.getVolunteer(volunteerId).getTotalHours()));
        SwingSupport.setRows(hoursTable, hoursRows());
    }

    private List<Object[]> hoursRows() {
        return volunteerController.viewHours(volunteerId).stream()
                .map(entry -> new Object[] { SwingSupport.formatDateTime(entry.getLoggedAt()),
                        String.format("%.2f", entry.getHours()), entry.getSource(), SwingSupport.orEmpty(entry.getNote()) })
                .toList();
    }
}
