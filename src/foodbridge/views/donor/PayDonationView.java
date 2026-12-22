package foodbridge.views.donor;

import java.awt.BorderLayout;
import java.awt.Dialog;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import foodbridge.controllers.DonationController;
import foodbridge.models.donations.Donation;
import foodbridge.models.donations.FoodDonation;
import foodbridge.models.donations.FoodItem;
import foodbridge.models.donations.MoneyDonation;
import foodbridge.models.donations.MoneyTotals;
import foodbridge.models.users.Donor;
import foodbridge.views.BackBar;
import foodbridge.views.Dialogs;
import foodbridge.views.UITheme;
import foodbridge.views.View;
import foodbridge.views.WindowManager;

/**
 * Donor "My donations" dialog: pay money donations (Strategy), cancel posted donations, inspect items & open receipts.
 */
public class PayDonationView implements View {
    private final DonationController donationController;
    private final Donor donor;
    private final JDialog dialog;
    private final DialogTask tasks;
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[] { "ID", "Date", "Type", "Details", "Status", "Payment" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);
    private final JLabel totalGiven = new JLabel(" ");

    public PayDonationView(DonationController donationController, Donor donor) {
        UITheme.install();
        this.donationController = donationController;
        this.donor = donor;
        this.dialog = new JDialog(WindowManager.getMainWindow(), "FoodBridge - My donations",
                Dialog.ModalityType.APPLICATION_MODAL);
        this.tasks = new DialogTask(dialog);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UITheme.styleTable(table);
        table.getColumnModel().getColumn(0).setMaxWidth(60);
        table.getColumnModel().getColumn(3).setPreferredWidth(320);

        JButton refresh = UITheme.ghostButton("Refresh");
        JButton viewItems = UITheme.secondaryButton("View items");
        JButton receipt = UITheme.secondaryButton("Receipt");
        JButton cancel = UITheme.dangerButton("Cancel donation");
        JButton pay = UITheme.primaryButton("Pay");

        pay.addActionListener(e -> onPay());
        cancel.addActionListener(e -> onCancel());
        viewItems.addActionListener(e -> onViewItems());
        receipt.addActionListener(e -> onReceipt());
        refresh.addActionListener(e -> reload());

        JPanel body = new JPanel(new BorderLayout(14, 14));
        body.setBackground(UITheme.BG_APP);
        body.setBorder(new EmptyBorder(16, 20, 16, 20));
        totalGiven.setFont(UITheme.FONT_BODY_BOLD);
        totalGiven.setForeground(UITheme.TEXT_PRIMARY);
        body.add(totalGiven, BorderLayout.NORTH);
        body.add(UITheme.titledCard("Your Donations", UITheme.scrollPane(table)), BorderLayout.CENTER);
        body.add(UITheme.actionBar(refresh, viewItems, receipt, cancel, pay), BorderLayout.SOUTH);

        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(UITheme.BG_APP);
        content.add(BackBar.create(dialog::dispose, "My Donations"), BorderLayout.NORTH);
        content.add(body, BorderLayout.CENTER);

        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setContentPane(content);
        WindowManager.positionWindow(dialog, 960, 520, 760, 420);
    }

    @Override
    public void show() {
        reload();
        dialog.setVisible(true);
    }

    /** Expires overdue donations, then loads the donor's list; both on a worker thread. */
    private void reload() {
        tasks.run("Error", () -> {
            donationController.expireOverdue();
            return donationController.listDonations(donor.getId());
        }, donations -> {
            totalGiven.setText(MoneyTotals.of(donations).format("Total given"));
            model.setRowCount(0);
            for (Donation d : donations) {
                String payment = "-";
                if (d instanceof MoneyDonation m) {
                    payment = m.isPaid() ? m.getMethod() + ", ref " + m.getTransactionId()
                            : m.getMethod() + ", unpaid";
                }
                model.addRow(new Object[] { d.getId(), d.getDate(), d.getType(), d.getDetails(),
                        d.getStatus().getName(), payment });
            }
        });
    }

    private void onPay() {
        Integer id = selectedId();
        if (id == null) {
            return;
        }
        tasks.run(() -> donationController.payMoneyDonation(id), result -> {
            if (result.isSuccessful()) {
                Dialogs.success(dialog, "Payment Successful",
                        result.getMessage() + "\nReference: " + result.getReference());
            } else {
                Dialogs.warning(dialog, "Payment Declined", result.getMessage());
            }
            reload();
        }, error -> {
            Dialogs.error(dialog, "Payment Error", error.getMessage());
            reload();
        });
    }

    private void onCancel() {
        Integer id = selectedId();
        if (id == null) {
            return;
        }
        if (!Dialogs.confirm(dialog, "Cancel Donation",
                "Cancel donation #" + id + "? This can only be done while it is still Posted.",
                "Cancel Donation", true)) {
            return;
        }
        tasks.run(() -> donationController.cancelDonation(id, donor.getId()), cancelled -> {
            if (cancelled) {
                Dialogs.success(dialog, "Donation Cancelled", "Donation #" + id + " has been cancelled.");
            } else {
                Dialogs.error(dialog, "Cannot Cancel", "Only donations that are still Posted can be cancelled.");
            }
            reload();
        }, error -> {
            Dialogs.error(dialog, "Error", error.getMessage());
            reload();
        });
    }

    private void onViewItems() {
        Integer id = selectedId();
        if (id == null) {
            return;
        }
        tasks.run("Error", () -> donationController.getDonation(id), d -> {
            if (!(d instanceof FoodDonation f)) {
                Dialogs.error(dialog, "Not a Food Donation", "Only food donations have item lists.");
                return;
            }
            StringBuilder text = new StringBuilder();
            for (FoodItem item : f.getItems()) {
                text.append("- ").append(item.getInfo()).append(item.isExpired() ? "  [EXPIRED]" : "").append('\n');
            }
            text.append("\nTotal quantity: ").append(f.getTotalQuantity())
                    .append("\nDonation expiry: ").append(f.getExpiryDate() == null ? "-" : f.getExpiryDate())
                    .append(f.isExpired() ? " (expired)" : "")
                    .append("\nPickup window: ").append(f.getPickupWindow() == null ? "-" : f.getPickupWindow());
            Dialogs.textPreview(dialog, "Donation #" + id + " Items", text.toString(), null, null);
        });
    }

    private void onReceipt() {
        Integer id = selectedId();
        if (id != null) {
            new ReceiptView(donationController, id, dialog).show();
        }
    }

    private Integer selectedId() {
        int row = table.getSelectedRow();
        if (row < 0) {
            Dialogs.info(dialog, "Select Donation", "Select a donation from the table first.");
            return null;
        }
        return (Integer) model.getValueAt(row, 0);
    }
}
