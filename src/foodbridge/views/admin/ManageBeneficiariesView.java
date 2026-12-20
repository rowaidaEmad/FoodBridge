package foodbridge.views.admin;

import java.awt.BorderLayout;
import java.awt.Component;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JLabel;
import javax.swing.RowFilter;
import javax.swing.table.TableRowSorter;
import foodbridge.views.DatePicker;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import foodbridge.controllers.BeneficiaryController;
import foodbridge.patterns.command.CommandInvoker;
import foodbridge.patterns.command.DecideRequestCommand;
import foodbridge.models.donations.FoodDonation;
import foodbridge.models.operations.DonationRequest;
import foodbridge.models.users.Beneficiary;
import foodbridge.models.users.User;
import foodbridge.models.users.Volunteer;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/** Admin beneficiary management: households, request decisions, and manual delivery records. */
public class ManageBeneficiariesView extends ModuleView {
    private final BeneficiaryController controller;
    private final CommandInvoker invoker;
    private final DefaultTableModel beneficiaries = tableModel("ID", "Name", "Email", "Household size", "Needs", "Active");
    private final DefaultTableModel requests = tableModel("ID", "Beneficiary", "Date", "Category", "Quantity", "Unit", "Status");
    private final JTable requestTable = table(requests);
    private final JComboBox<Beneficiary> recipient = new JComboBox<>();
    private final JComboBox<FoodDonation> donation = new JComboBox<>();
    private final JComboBox<Volunteer> volunteer = new JComboBox<>();
    private final DatePicker date = new DatePicker();
    private final JTabbedPane tabs = new JTabbedPane();
    private final JComboBox<String> statusFilter = new JComboBox<>(
            new String[] {"ALL", "PENDING", "APPROVED", "REJECTED", "CANCELLED"});
    private final JLabel source = new JLabel("Manual distribution");
    private List<DonationRequest> loadedRequests = List.of();
    private List<FoodDonation> foods = List.of();
    private Integer requestId;
    private final JTextField quantity = new JTextField();

    private record Data(List<Beneficiary> beneficiaries, List<DonationRequest> requests,
            List<FoodDonation> donations, List<Volunteer> volunteers) { }

    public ManageBeneficiariesView(BeneficiaryController controller, CommandInvoker invoker) {
        super("FoodBridge - Manage beneficiaries", 1080, 660);
        this.controller = controller;
        this.invoker = invoker;
        recipient.setRenderer(new UserRenderer());
        volunteer.setRenderer(new UserRenderer());

        date.setDate(LocalDate.now());
        UITheme.styleTabs(tabs);

        JPanel benTab = UITheme.cardPanel();
        benTab.add(scroll(table(beneficiaries)), BorderLayout.CENTER);
        tabs.addTab("Beneficiaries", benTab);

        JPanel requestPanel = UITheme.cardPanel();
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(requests);
        requestTable.setRowSorter(sorter);
        statusFilter.addActionListener(event -> {
            String status = (String) statusFilter.getSelectedItem();
            sorter.setRowFilter("ALL".equals(status) ? null : RowFilter.regexFilter("^" + status + "$", 6));
        });
        JPanel filter = form();
        field(filter, "Request status", statusFilter);
        requestPanel.add(filter, BorderLayout.NORTH);
        requestPanel.add(scroll(requestTable), BorderLayout.CENTER);
        JPanel decisions = UITheme.actionBar(
                button("Fulfill approved request", this::prefill),
                dangerButton("Reject selected", () -> decide("REJECTED")),
                primaryButton("Approve selected", () -> decide("APPROVED")));
        requestPanel.add(decisions, BorderLayout.SOUTH);
        tabs.addTab("Requests", requestPanel);

        JPanel deliveryForm = form();
        field(deliveryForm, "Source", source);
        field(deliveryForm, "Beneficiary", recipient);
        field(deliveryForm, "Food donation", donation);
        field(deliveryForm, "Volunteer (optional)", volunteer);
        field(deliveryForm, "Delivery date", date);
        field(deliveryForm, "Recorded quantity", quantity);

        JPanel delivery = new JPanel(new BorderLayout(12, 12));
        delivery.setBackground(UITheme.BG_APP);
        delivery.setBorder(new EmptyBorder(12, 0, 0, 0));
        JPanel deliveryCard = UITheme.titledCard("Record Food Distribution", deliveryForm);
        deliveryCard.add(UITheme.actionBar(ghostButton("Clear form", this::clearForm),
                primaryButton("Record distribution", this::record)), BorderLayout.SOUTH);
        delivery.add(deliveryCard, BorderLayout.NORTH);
        tabs.addTab("Record distribution", delivery);

        content.add(tabs, BorderLayout.CENTER);
        content.add(UITheme.actionBar(ghostButton("Refresh", this::refresh)), BorderLayout.SOUTH);
    }

    @Override
    protected void refresh() {
        task(() -> new Data(controller.listBeneficiaries(), controller.listAllRequests(),
                controller.listFoodDonations(), controller.listVolunteers()), data -> {
            beneficiaries.setRowCount(0);
            requests.setRowCount(0);
            recipient.removeAllItems();
            for (Beneficiary b : data.beneficiaries()) {
                beneficiaries.addRow(new Object[] { b.getId(), b.getName(), b.getEmail(), b.getHouseholdSize(),
                        b.getNeeds(), b.isActive() ? "Yes" : "No" });
                if (b.isActive()) {
                    recipient.addItem(b);
                }
            }
            loadedRequests = data.requests();
            for (DonationRequest r : loadedRequests) {
                requests.addRow(new Object[] { r.getId(), r.getBeneficiary().getName(), r.getDate(),
                        r.getCategory().getName(), r.getQuantity(), r.getUnit().getName(), r.getStatus() });
            }
            foods = data.donations();
            volunteer.removeAllItems();
            volunteer.addItem(null);
            data.volunteers().forEach(volunteer::addItem);
            clearForm();
        });
    }

    private void clearForm() {
        requestId = null;
        source.setText("Manual distribution");
        recipient.setEnabled(true);
        choices(donation, foods);
        quantity.setText("");
        date.setDate(LocalDate.now());
        volunteer.setSelectedItem(null);
    }

    private void prefill() {
        int row = requestTable.getSelectedRow();
        if (row < 0) throw new IllegalArgumentException("Select an approved request first.");
        DonationRequest request = loadedRequests.get(requestTable.convertRowIndexToModel(row));
        if (!"APPROVED".equals(request.getStatus())) {
            throw new IllegalArgumentException("Only approved requests can prefill a distribution.");
        }
        List<FoodDonation> matching = foods.stream()
                .filter(food -> BeneficiaryController.matchesRequest(food, request)).toList();
        if (matching.isEmpty()) {
            throw new IllegalArgumentException("No donation matches the requested food category and unit.");
        }
        for (int i = 0; i < recipient.getItemCount(); i++) {
            if (recipient.getItemAt(i).getId() == request.getBeneficiary().getId()) {
                requestId = request.getId();
                source.setText("Request #" + requestId + " — " + request.getCategory().getName()
                        + " (" + request.getUnit().getName() + ")");
                recipient.setSelectedIndex(i);
                recipient.setEnabled(false);
                choices(donation, matching);
                quantity.setText(request.getQuantity().stripTrailingZeros().toPlainString());
                date.setDate(LocalDate.now());
                volunteer.setSelectedItem(null);
                tabs.setSelectedIndex(2);
                return;
            }
        }
        throw new IllegalArgumentException("This beneficiary is no longer active.");
    }

    private void decide(String status) {
        int row = requestTable.getSelectedRow();
        if (row < 0) {
            throw new IllegalArgumentException("Select a request first.");
        }
        int modelRow = requestTable.convertRowIndexToModel(row);
        int id = ((Number) requests.getValueAt(modelRow, 0)).intValue();
        if (!"PENDING".equals(requests.getValueAt(modelRow, 6))) {
            throw new IllegalArgumentException("Only pending requests can be approved or rejected.");
        }
        task(() -> {
            DecideRequestCommand command = new DecideRequestCommand(controller, id, status);
            invoker.execute(command);
            return command.wasNotified();
        }, notified -> {
            message("Request " + status.toLowerCase() + "." + notificationNote(notified));
            refresh();
        });
    }

    private void record() {
        Beneficiary b = (Beneficiary) recipient.getSelectedItem();
        FoodDonation food = (FoodDonation) donation.getSelectedItem();
        Volunteer v = (Volunteer) volunteer.getSelectedItem();
        if (b == null || food == null) {
            throw new IllegalArgumentException(
                    "Select a beneficiary and an existing food donation. Create food donations in the donation module first.");
        }
        LocalDate delivered = date.getDate();
        BigDecimal amount = new BigDecimal(quantity.getText().trim());
        task(() -> controller.recordDistribution(b.getId(), food.getId(), v == null ? null : v.getId(),
                delivered, amount, requestId), notified -> {
            quantity.setText("");
            message("Distribution recorded." + notificationNote(notified));
            refresh();
        });
    }

    private static String notificationNote(boolean notified) {
        return notified ? "" : " The beneficiary notification could not be sent.";
    }

    private static class UserRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                boolean focus) {
            super.getListCellRendererComponent(list, value, index, selected, focus);
            setText(value instanceof User user ? "#" + user.getId() + " - " + user.getName() : "Not recorded");
            return this;
        }
    }
}
