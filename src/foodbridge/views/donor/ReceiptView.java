package foodbridge.views.donor;

import java.awt.BorderLayout;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.concurrent.ExecutionException;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;

import foodbridge.controllers.DonationController;
import foodbridge.models.donations.Receipt;
import foodbridge.patterns.decorator.ReceiptOptions;
import foodbridge.views.BackBar;
import foodbridge.views.Dialogs;
import foodbridge.views.UITheme;
import foodbridge.views.View;
import foodbridge.views.WindowManager;

/**
 * Decorated donation receipt viewer; talks only to DonationController.
 */
public class ReceiptView implements View {
    private final DonationController donationController;
    private final int donationId;
    private final JDialog dialog;
    private final JCheckBox thankYou = new JCheckBox("Include thank-you message");
    private final JCheckBox taxInfo = new JCheckBox("Include tax information");
    private final JTextArea text = new JTextArea();
    private final JButton refresh = UITheme.primaryButton("Refresh receipt");
    private Receipt receipt;

    public ReceiptView(DonationController donationController, int donationId) {
        this(donationController, donationId, WindowManager.getMainWindow());
    }

    public ReceiptView(DonationController donationController, int donationId, Window owner) {
        UITheme.install();
        this.donationController = donationController;
        this.donationId = donationId;
        this.dialog = new JDialog(owner, "FoodBridge - Receipt for donation #" + donationId,
                Dialog.ModalityType.APPLICATION_MODAL);

        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setFont(UITheme.FONT_MONO);
        text.setBackground(UITheme.BG_SURFACE);
        text.setForeground(UITheme.TEXT_PRIMARY);
        text.setBorder(new EmptyBorder(14, 16, 14, 16));

        UITheme.styleInput(thankYou);
        UITheme.styleInput(taxInfo);

        JPanel checks = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 4));
        checks.setOpaque(false);
        checks.add(thankYou);
        checks.add(taxInfo);

        JPanel footer = new JPanel(new BorderLayout(10, 0));
        footer.setOpaque(false);
        footer.add(checks, BorderLayout.WEST);
        footer.add(UITheme.actionBar(refresh), BorderLayout.EAST);

        thankYou.addActionListener(e -> reload());
        taxInfo.addActionListener(e -> reload());
        refresh.addActionListener(e -> reload());

        JPanel body = new JPanel(new BorderLayout(14, 14));
        body.setBackground(UITheme.BG_APP);
        body.setBorder(new EmptyBorder(16, 20, 16, 20));
        body.add(UITheme.titledCard("Formatted Receipt", UITheme.scrollPane(text)), BorderLayout.CENTER);
        body.add(footer, BorderLayout.SOUTH);

        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(UITheme.BG_APP);
        content.add(BackBar.create(dialog::dispose, "Donation Receipt #" + donationId), BorderLayout.NORTH);
        content.add(body, BorderLayout.CENTER);

        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setContentPane(content);
        dialog.setSize(800, 560);
        dialog.setMinimumSize(new Dimension(620, 420));
        dialog.setLocationRelativeTo(owner);
    }

    @Override
    public void show() {
        reload();
        dialog.setVisible(true);
    }

    private void reload() {
        ReceiptOptions options = new ReceiptOptions(thankYou.isSelected(), taxInfo.isSelected());
        setBusy(true);
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                if (receipt == null) {
                    receipt = donationController.createReceipt(donationId);
                }
                return donationController.getReceiptText(receipt.getId(), options);
            }

            @Override
            protected void done() {
                if (!dialog.isDisplayable()) {
                    return;
                }
                try {
                    text.setText(get());
                    text.setCaretPosition(0);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ex) {
                    Dialogs.error(dialog, "Receipt", ex.getCause().getMessage());
                    if (receipt == null) {
                        dialog.dispose();
                    }
                } finally {
                    setBusy(false);
                }
            }
        }.execute();
    }

    private void setBusy(boolean busy) {
        thankYou.setEnabled(!busy);
        taxInfo.setEnabled(!busy);
        refresh.setEnabled(!busy);
    }
}
