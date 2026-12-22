package foodbridge.views.admin;

import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.RowFilter;
import javax.swing.table.DefaultTableModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.TableRowSorter;

import foodbridge.controllers.DonationController;
import foodbridge.models.donations.Donation;
import foodbridge.models.donations.FoodDonation;
import foodbridge.models.donations.FoodItem;
import foodbridge.models.donations.MoneyDonation;
import foodbridge.models.donations.MoneyTotals;
import foodbridge.models.lookups.DonationStatus;
import foodbridge.views.Dialogs;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/**
 * Admin donation management: filter, inspect and cancel donations, and run the expiry check.
 * Talks only to DonationController, which checks the MANAGE_DONATIONS permission.
 */
public class ManageDonationsView extends ModuleView {
    private static final String ALL = "All";
    private static final int STATUS_COLUMN = 5;
    private static final int TYPE_COLUMN = 1;

    private final DonationController controller;
    private final DefaultTableModel model = tableModel("ID", "Type", "Donor", "Area", "Date", "Status", "Amount / items");
    private final JTable table = table(model);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
    private final JComboBox<String> statusFilter = new JComboBox<>(new String[] { ALL });
    private final JComboBox<String> typeFilter = new JComboBox<>(new String[] { ALL, "Money", "Food" });
    private final JLabel moneySummary = new JLabel(" ");
    private final JButton cancelButton;
    private List<Donation> loaded = List.of();
    private boolean expiryChecked;

    private record Data(List<Donation> donations, List<DonationStatus> statuses, int expired) { }

    public ManageDonationsView(DonationController controller) {
        super("FoodBridge - Manage donations", 1080, 660);
        this.controller = controller;

        table.setRowSorter(sorter);
        table.getColumnModel().getColumn(6).setPreferredWidth(320);
        table.getSelectionModel().addListSelectionListener(e -> updateCancelButton());
        statusFilter.addActionListener(e -> applyFilters());
        typeFilter.addActionListener(e -> applyFilters());

        JPanel filters = form();
        field(filters, "Status", statusFilter);
        field(filters, "Type", typeFilter);

        cancelButton = dangerButton("Cancel donation", this::cancelSelected);
        cancelButton.setEnabled(false);

        moneySummary.setFont(UITheme.FONT_BODY_BOLD);
        moneySummary.setForeground(UITheme.TEXT_PRIMARY);
        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(UITheme.BG_SURFACE);
        JPanel summaryRow = new JPanel(new BorderLayout());
        summaryRow.setBackground(UITheme.BG_SURFACE);
        summaryRow.setBorder(new EmptyBorder(8, 12, 0, 12));
        summaryRow.add(moneySummary, BorderLayout.WEST);
        top.add(summaryRow, BorderLayout.NORTH);
        top.add(filters, BorderLayout.CENTER);

        JPanel card = UITheme.cardPanel();
        card.add(top, BorderLayout.NORTH);
        card.add(scroll(table), BorderLayout.CENTER);
        card.add(UITheme.actionBar(ghostButton("Refresh", this::refresh),
                button("Run expiry check", this::runExpiryCheck),
                button("Donor totals", this::showDonorTotals),
                button("View details", this::viewDetails),
                cancelButton), BorderLayout.SOUTH);
        content.add(card, BorderLayout.CENTER);
    }

    /** The first load also runs the expiry check, so overdue donations show as Expired when the admin opens this. */
    @Override
    protected void refresh() {
        boolean check = !expiryChecked;
        expiryChecked = true;
        task(() -> {
            int expired = check ? controller.adminExpireOverdue() : 0;
            return new Data(controller.listAllDonations(), controller.listDonationStatuses(), expired);
        }, data -> {
            show(data);
            if (data.expired() > 0) {
                message(data.expired() + " overdue donation(s) marked Expired.");
            }
        });
    }

    private void show(Data data) {
        Object selectedStatus = statusFilter.getSelectedItem();
        sorter.setRowFilter(null);
        loaded = new ArrayList<>(data.donations());
        moneySummary.setText(moneySummary(loaded));
        model.setRowCount(0);
        for (Donation d : loaded) {
            model.addRow(new Object[] { d.getId(), capitalize(d.getType()), d.getDonor().getName(),
                    d.getArea() == null ? "-" : d.getArea().toString(), d.getDate(), d.getStatus().getName(),
                    summary(d) });
        }
        statusFilter.removeAllItems();
        statusFilter.addItem(ALL);
        data.statuses().forEach(s -> statusFilter.addItem(s.getName()));
        statusFilter.setSelectedItem(selectedStatus);
        if (statusFilter.getSelectedItem() == null) {
            statusFilter.setSelectedItem(ALL);
        }
        applyFilters();
        updateCancelButton();
    }

    /**
     * One line for the admin: money received (paid donations) and money still awaiting payment (Posted, unpaid).
     * Cancelled and Expired donations are not counted. Calculated from the loaded list, so it needs no extra query.
     */
    public static String moneySummary(List<Donation> donations) {
        return MoneyTotals.of(donations).format("Money received");
    }

    /**
     * Money per donor, biggest paid total first: what each donor has paid and what is still awaiting payment
     * (same counting rules as moneySummary). Donors with no money donations are left out.
     */
    public static String donorTotals(List<Donation> donations) {
        Map<Integer, List<Donation>> byDonor = new LinkedHashMap<>();
        for (Donation d : donations) {
            if (d instanceof MoneyDonation && d.getDonor() != null) {
                byDonor.computeIfAbsent(d.getDonor().getId(), id -> new ArrayList<>()).add(d);
            }
        }
        StringBuilder text = new StringBuilder();
        byDonor.values().stream()
                .filter(list -> !MoneyTotals.of(list).isEmpty())
                .sorted((x, y) -> Double.compare(MoneyTotals.of(y).getPaid(), MoneyTotals.of(x).getPaid()))
                .forEach(list -> {
                    MoneyTotals t = MoneyTotals.of(list);
                    text.append(String.format("%s%n    paid %,.2f (%d donation%s), awaiting payment %,.2f%n",
                            list.get(0).getDonor().getName(), t.getPaid(), t.getPaidCount(),
                            t.getPaidCount() == 1 ? "" : "s", t.getAwaiting()));
                });
        return text.length() == 0 ? "No money donations yet." : text.toString();
    }

    private void showDonorTotals() {
        Dialogs.textPreview(frame, "Money by donor", donorTotals(loaded), null, null);
    }

    private void applyFilters() {
        List<RowFilter<DefaultTableModel, Integer>> filters = new ArrayList<>();
        String status = (String) statusFilter.getSelectedItem();
        if (status != null && !ALL.equals(status)) {
            filters.add(RowFilter.regexFilter("^" + java.util.regex.Pattern.quote(status) + "$", STATUS_COLUMN));
        }
        String type = (String) typeFilter.getSelectedItem();
        if (type != null && !ALL.equals(type)) {
            filters.add(RowFilter.regexFilter("^" + type + "$", TYPE_COLUMN));
        }
        sorter.setRowFilter(filters.isEmpty() ? null : RowFilter.andFilter(filters));
    }

    private void updateCancelButton() {
        Donation d = selected();
        cancelButton.setEnabled(d != null && d.getStatus() != null
                && DonationStatus.POSTED.equals(d.getStatus().getName()));
    }

    private void cancelSelected() {
        Donation d = selected();
        if (d == null) {
            throw new IllegalArgumentException("Select a donation first.");
        }
        if (!DonationStatus.POSTED.equals(d.getStatus().getName())) {
            throw new IllegalArgumentException("Only donations that are still Posted can be cancelled.");
        }
        if (!Dialogs.confirm(frame, "Cancel Donation", "Cancel donation #" + d.getId() + "?"
                + (d instanceof FoodDonation ? " Its pickup task will be cancelled too." : ""),
                "Cancel Donation", true)) {
            return;
        }
        int id = d.getId();
        task(() -> controller.adminCancelDonation(id), cancelled -> {
            message(cancelled ? "Donation #" + id + " has been cancelled."
                    : "Donation #" + id + " could not be cancelled because it is no longer Posted.");
            refresh();
        });
    }

    private void runExpiryCheck() {
        task(controller::adminExpireOverdue, count -> {
            message(count == 0 ? "No overdue donations found."
                    : count + " overdue donation(s) marked Expired.");
            refresh();
        });
    }

    private void viewDetails() {
        Donation d = selected();
        if (d == null) {
            throw new IllegalArgumentException("Select a donation first.");
        }
        StringBuilder text = new StringBuilder();
        text.append("Donation #").append(d.getId()).append('\n')
                .append("Type: ").append(capitalize(d.getType())).append('\n')
                .append("Donor: ").append(d.getDonor().getName()).append('\n')
                .append("Area: ").append(d.getArea() == null ? "-" : d.getArea()).append('\n')
                .append("Date: ").append(d.getDate()).append('\n')
                .append("Status: ").append(d.getStatus().getName()).append('\n');
        if (d instanceof MoneyDonation m) {
            text.append(String.format("Amount: %.2f%n", m.getAmount()))
                    .append("Method: ").append(m.getMethod()).append('\n')
                    .append("Payment: ").append(m.isPaid() ? "paid, ref " + m.getTransactionId() : "unpaid");
        } else if (d instanceof FoodDonation f) {
            text.append("Items:\n");
            for (FoodItem item : f.getItems()) {
                text.append("- ").append(item.getInfo()).append('\n');
            }
            text.append("Donation expiry: ").append(f.getExpiryDate() == null ? "-" : f.getExpiryDate()).append('\n')
                    .append("Pickup window: ").append(f.getPickupWindow() == null ? "-" : f.getPickupWindow());
        }
        Dialogs.textPreview(frame, "Donation #" + d.getId(), text.toString(), null, null);
    }

    private Donation selected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return null;
        }
        return loaded.get(table.convertRowIndexToModel(row));
    }

    private static String summary(Donation d) {
        if (d instanceof MoneyDonation m) {
            return String.format("%.2f (%s, %s)", m.getAmount(), m.getMethod(), m.isPaid() ? "paid" : "unpaid");
        }
        if (d instanceof FoodDonation f) {
            return f.getItems().stream().map(FoodItem::getInfo).collect(Collectors.joining(", "));
        }
        return "";
    }

    private static String capitalize(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
