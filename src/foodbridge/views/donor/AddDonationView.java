package foodbridge.views.donor;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import foodbridge.controllers.DonationController;
import foodbridge.models.donations.DonationDetails;
import foodbridge.models.donations.FoodItem;
import foodbridge.models.donations.MoneyDonation;
import foodbridge.models.donations.PaymentInput;
import foodbridge.models.lookups.Area;
import foodbridge.models.lookups.FoodCategory;
import foodbridge.models.lookups.Unit;
import foodbridge.models.users.Donor;
import foodbridge.patterns.decorator.ReceiptOptions;
import foodbridge.patterns.facade.DonationWorkflowResult;
import foodbridge.patterns.strategy.CashStrategy;
import foodbridge.patterns.strategy.CheckStrategy;
import foodbridge.patterns.strategy.OnlineStrategy;
import foodbridge.views.BackBar;
import foodbridge.views.DatePicker;
import foodbridge.views.Dialogs;
import foodbridge.views.UITheme;
import foodbridge.views.View;
import foodbridge.views.WindowManager;

/**
 * Modern modal Add Donation screen (Money & Food tabs); talks only to DonationController.
 */
public class AddDonationView implements View {
    private final DonationController donationController;
    private final Donor donor;
    private final JDialog dialog;
    private final DialogTask tasks;

    private final JTextField amountField = new JTextField(14);
    private final JComboBox<String> methodBox = new JComboBox<>(MoneyDonation.METHODS.toArray(new String[0]));
    private final JTextField cardholderField = new JTextField(20);
    private final JTextField cardNumberField = new JTextField(20);
    private final JTextField expiryFieldCard = new JTextField(8);
    private final JTextField cvvField = new JTextField(6);
    private final JTextField checkNumberField = new JTextField(16);
    private final JTextField bankNameField = new JTextField(20);
    private final JTextField cashPhoneField = new JTextField(16);
    private final JTextField cashNoteField = new JTextField(22);
    private final JCheckBox thankYou = new JCheckBox("Thank-you message", true);
    private final JCheckBox taxInfo = new JCheckBox("Tax information", true);

    private final List<FoodItem> items = new ArrayList<>();
    private final DefaultTableModel itemsModel = new DefaultTableModel(
            new Object[] { "Name", "Quantity", "Unit", "Category", "Allergens", "Expiry" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable itemsTable = new JTable(itemsModel);
    private final JTextField itemName = new JTextField(12);
    private final JTextField itemQuantity = new JTextField(6);
    private final JComboBox<Unit> itemUnit = new JComboBox<>();
    private final JComboBox<FoodCategory> itemCategory = new JComboBox<>();
    private final JTextField itemAllergens = new JTextField(10);
    private final DatePicker itemExpiry = new DatePicker();
    private final DatePicker expiryField = new DatePicker();
    private final JComboBox<Area> areaBox = new JComboBox<>();
    private final JTextField pickupField = new JTextField(16);

    public AddDonationView(DonationController donationController, Donor donor) {
        UITheme.install();
        this.donationController = donationController;
        this.donor = donor;
        this.dialog = new JDialog(WindowManager.getMainWindow(), "FoodBridge - Add donation",
                Dialog.ModalityType.APPLICATION_MODAL);
        this.tasks = new DialogTask(dialog);

        itemExpiry.setMinDate(LocalDate.now());
        expiryField.setMinDate(LocalDate.now());
        itemsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UITheme.styleTable(itemsTable);

        JTabbedPane tabs = new JTabbedPane();
        UITheme.styleTabs(tabs);
        tabs.addTab("Money Donation", moneyPanel());
        tabs.addTab("Food Donation", foodPanel());

        JPanel body = new JPanel(new BorderLayout());
        body.setBackground(UITheme.BG_APP);
        body.setBorder(new EmptyBorder(16, 20, 16, 20));
        body.add(tabs, BorderLayout.CENTER);

        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(UITheme.BG_APP);
        page.add(BackBar.create(dialog::dispose, "Add Donation"), BorderLayout.NORTH);
        page.add(body, BorderLayout.CENTER);

        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setContentPane(page);
        WindowManager.positionWindow(dialog, 960, 720, 820, 650);
    }

    private record FormData(List<Unit> units, List<FoodCategory> categories, List<Area> areas) { }

    /**
     * The lists load on a worker thread. The task is started before the modal dialog opens; its result is
     * applied on the event thread once the dialog is showing. If it fails the dialog is closed again.
     */
    @Override
    public void show() {
        tasks.run(() -> new FormData(donationController.listUnits(), donationController.listFoodCategories(),
                donationController.listAreas()), data -> {
            itemUnit.removeAllItems();
            itemCategory.removeAllItems();
            areaBox.removeAllItems();
            data.units().forEach(itemUnit::addItem);
            data.categories().forEach(itemCategory::addItem);
            for (Area a : data.areas()) {
                areaBox.addItem(a);
                if (donor.getArea() != null && donor.getArea().getId() == a.getId()) {
                    areaBox.setSelectedItem(a);
                }
            }
        }, error -> {
            Dialogs.error(dialog, "Cannot Load Form", error.getMessage());
            dialog.dispose();
        });
        dialog.setVisible(true);
    }

    private JPanel moneyPanel() {
        UITheme.styleInput(amountField);
        UITheme.styleInput(methodBox);
        UITheme.styleInput(cardholderField);
        UITheme.styleInput(cardNumberField);
        UITheme.styleInput(expiryFieldCard);
        UITheme.styleInput(cvvField);
        UITheme.styleInput(checkNumberField);
        UITheme.styleInput(bankNameField);
        UITheme.styleInput(cashPhoneField);
        UITheme.styleInput(cashNoteField);

        if (donor != null && donor.getName() != null && cardholderField.getText().isBlank()) {
            cardholderField.setText(donor.getName());
        }
        if (donor != null && donor.getPhone() != null && cashPhoneField.getText().isBlank()) {
            cashPhoneField.setText(donor.getPhone());
        }

        CardLayout methodCards = new CardLayout();
        JPanel methodPanel = new JPanel(methodCards);
        methodPanel.setOpaque(false);

        JPanel onlineForm = new JPanel(new GridBagLayout());
        onlineForm.setOpaque(false);
        addRow(onlineForm, 0, "Cardholder name (letters)", cardholderField);
        addRow(onlineForm, 1, "Card number (16 digits)", cardNumberField);
        addRow(onlineForm, 2, "Expiry (MM/YY)", expiryFieldCard);
        addRow(onlineForm, 3, "CVV (3-4 digits)", cvvField);

        JPanel checkForm = new JPanel(new GridBagLayout());
        checkForm.setOpaque(false);
        addRow(checkForm, 0, "Check number (6-12 digits)", checkNumberField);
        addRow(checkForm, 1, "Bank name", bankNameField);

        JPanel cashForm = new JPanel(new GridBagLayout());
        cashForm.setOpaque(false);
        addRow(cashForm, 0, "Contact phone (optional, 8-15 digits)", cashPhoneField);
        addRow(cashForm, 1, "Pickup note (optional)", cashNoteField);

        methodPanel.add(cashForm, "cash");
        methodPanel.add(checkForm, "check");
        methodPanel.add(onlineForm, "online");
        methodBox.addActionListener(e -> {
            String selected = (String) methodBox.getSelectedItem();
            if (selected != null) {
                methodCards.show(methodPanel, selected);
            }
        });
        methodCards.show(methodPanel, (String) methodBox.getSelectedItem());

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        addRow(form, 0, "Amount", amountField);
        addRow(form, 1, "Payment method", methodBox);
        UITheme.styleInput(thankYou);
        UITheme.styleInput(taxInfo);
        JPanel receiptChecks = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
        receiptChecks.setOpaque(false);
        receiptChecks.add(thankYou);
        receiptChecks.add(taxInfo);
        addRow(form, 2, "Receipt options", receiptChecks);

        JPanel methodCard = UITheme.titledCard("Payment Details", methodPanel);

        JPanel moneyContent = new JPanel(new BorderLayout(0, 12));
        moneyContent.setOpaque(false);
        moneyContent.add(form, BorderLayout.NORTH);
        moneyContent.add(methodCard, BorderLayout.CENTER);

        JButton save = UITheme.primaryButton("Donate & Pay");
        save.addActionListener(e -> {
            try {
                String method = (String) methodBox.getSelectedItem();
                PaymentInput paymentInput = buildAndValidatePaymentInput(method);
                DonationDetails details = new DonationDetails();
                details.setDonor(donor);
                details.setAmount(new BigDecimal(amountField.getText().trim()));
                details.setMethod(method);
                details.setPaymentInput(paymentInput);
                ReceiptOptions options = new ReceiptOptions(thankYou.isSelected(), taxInfo.isSelected());
                tasks.run("Cannot Save", () -> donationController.donateAndPay(details, options), result -> {
                    if (!result.isSuccessful()) {
                        Dialogs.warning(dialog, "Payment Declined", result.getMessage()
                                + "\nDonation #" + result.getDonationId()
                                + " was saved; you can pay it from 'My donations'.");
                    } else if (result.getReceiptText() == null) {
                        Dialogs.warning(dialog, "Payment Successful", result.getMessage());
                    } else {
                        Dialogs.textPreview(dialog, "Receipt for donation #" + result.getDonationId(),
                                result.getReceiptText(), null, null);
                    }
                    dialog.dispose();
                });
            } catch (NumberFormatException ex) {
                Dialogs.error(dialog, "Invalid Amount", "Enter a valid amount, e.g. 500.");
            } catch (RuntimeException ex) {
                Dialogs.error(dialog, "Cannot Save", ex.getMessage());
            }
        });

        JPanel card = UITheme.titledCard("Monetary Contribution", moneyContent);
        card.add(UITheme.actionBar(save), BorderLayout.SOUTH);

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setBackground(UITheme.BG_APP);
        wrap.setBorder(new EmptyBorder(14, 0, 0, 0));
        wrap.add(card, BorderLayout.NORTH);
        return wrap;
    }

    private PaymentInput buildAndValidatePaymentInput(String method) {
        if ("online".equals(method)) {
            PaymentInput input = PaymentInput.online(
                    cardholderField.getText(), cardNumberField.getText(),
                    expiryFieldCard.getText(), cvvField.getText());
            String error = OnlineStrategy.validateInput(input);
            if (error != null) {
                throw new IllegalArgumentException(error);
            }
            return input;
        }
        if ("check".equals(method)) {
            PaymentInput input = PaymentInput.check(checkNumberField.getText(), bankNameField.getText());
            String error = CheckStrategy.validateInput(input);
            if (error != null) {
                throw new IllegalArgumentException(error);
            }
            return input;
        }
        PaymentInput input = PaymentInput.cash(cashPhoneField.getText(), cashNoteField.getText());
        String error = CashStrategy.validateInput(input);
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
        return input;
    }

    private JPanel foodPanel() {
        itemUnit.setRenderer(nameRenderer());
        itemCategory.setRenderer(nameRenderer());
        UITheme.styleInput(itemName);
        UITheme.styleInput(itemQuantity);
        UITheme.styleInput(itemUnit);
        UITheme.styleInput(itemCategory);
        UITheme.styleInput(itemAllergens);
        UITheme.styleInput(areaBox);
        UITheme.styleInput(pickupField);

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        row1.setOpaque(false);
        row1.add(boldLabel("Item"));
        row1.add(itemName);
        row1.add(boldLabel("Qty"));
        row1.add(itemQuantity);
        row1.add(boldLabel("Unit"));
        row1.add(itemUnit);
        row1.add(boldLabel("Category"));
        row1.add(itemCategory);

        JButton addItem = UITheme.secondaryButton("Add item");
        addItem.addActionListener(e -> onAddItem());
        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        row2.setOpaque(false);
        row2.add(boldLabel("Allergens"));
        row2.add(itemAllergens);
        row2.add(boldLabel("Expiry"));
        row2.add(itemExpiry);
        row2.add(addItem);

        JPanel itemInputs = new JPanel(new BorderLayout(4, 4));
        itemInputs.setOpaque(false);
        itemInputs.add(row1, BorderLayout.NORTH);
        itemInputs.add(row2, BorderLayout.SOUTH);
        JPanel itemCard = UITheme.titledCard("Add Food Item", itemInputs);

        JPanel pickupRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        pickupRow.setOpaque(false);
        pickupRow.add(boldLabel("Donation expiry"));
        pickupRow.add(expiryField);
        pickupRow.add(boldLabel("Pickup area"));
        pickupRow.add(areaBox);
        pickupRow.add(boldLabel("Pickup window"));
        pickupRow.add(pickupField);

        JButton removeItem = UITheme.dangerButton("Remove selected item");
        removeItem.addActionListener(e -> {
            int row = itemsTable.getSelectedRow();
            if (row >= 0) {
                items.remove(row);
                itemsModel.removeRow(row);
            }
        });
        JButton save = UITheme.primaryButton("Save food donation");
        save.addActionListener(e -> onSaveFood());

        JPanel bottomCard = UITheme.titledCard("Pickup Details", pickupRow);
        bottomCard.add(UITheme.actionBar(removeItem, save), BorderLayout.SOUTH);

        JPanel panel = new JPanel(new BorderLayout(12, 12));
        panel.setBackground(UITheme.BG_APP);
        panel.setBorder(new EmptyBorder(12, 0, 0, 0));
        panel.add(itemCard, BorderLayout.NORTH);
        panel.add(UITheme.titledCard("Items in Donation", UITheme.scrollPane(itemsTable)), BorderLayout.CENTER);
        panel.add(bottomCard, BorderLayout.SOUTH);
        return panel;
    }

    private void onAddItem() {
        try {
            FoodItem item = new FoodItem();
            item.setName(itemName.getText());
            item.setQuantity(Double.parseDouble(itemQuantity.getText().trim()));
            item.setUnit((Unit) itemUnit.getSelectedItem());
            item.setCategory((FoodCategory) itemCategory.getSelectedItem());
            item.setAllergens(itemAllergens.getText().isBlank() ? null : itemAllergens.getText().trim());
            item.setExpiryDate(itemExpiry.getDate());
            items.add(item);
            itemsModel.addRow(new Object[] { item.getName(), item.getQuantity(), item.getUnit().getName(),
                    item.getCategory().getName(), item.getAllergens(), item.getExpiryDate() });
            itemName.setText("");
            itemQuantity.setText("");
            itemAllergens.setText("");
            itemExpiry.setDate(null);
        } catch (NumberFormatException ex) {
            Dialogs.error(dialog, "Invalid Quantity", "Enter a valid quantity, e.g. 10.");
        } catch (RuntimeException ex) {
            Dialogs.error(dialog, "Cannot Add Item", ex.getMessage());
        }
    }

    private void onSaveFood() {
        if (items.isEmpty()) {
            Dialogs.error(dialog, "No Items", "Add at least one food item before saving.");
            return;
        }
        try {
            DonationDetails details = new DonationDetails();
            details.setDonor(donor);
            details.setItems(new ArrayList<>(items));
            details.setExpiryDate(expiryField.getDate());
            details.setArea((Area) areaBox.getSelectedItem());
            details.setPickupWindow(pickupField.getText().isBlank() ? null : pickupField.getText().trim());
            int count = items.size();
            tasks.run("Cannot Save", () -> donationController.donateFood(details), id -> {
                Dialogs.success(dialog, "Donation Saved", "Food donation #" + id + " saved with " + count + " item(s).");
                dialog.dispose();
            });
        } catch (RuntimeException ex) {
            Dialogs.error(dialog, "Cannot Save", ex.getMessage());
        }
    }

    private static JLabel boldLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(UITheme.FONT_BODY_BOLD);
        lbl.setForeground(UITheme.TEXT_SECONDARY);
        return lbl;
    }

    private static void addRow(JPanel panel, int row, String label, JComponent input) {
        GridBagConstraints lc = new GridBagConstraints();
        lc.gridx = 0;
        lc.gridy = row;
        lc.anchor = GridBagConstraints.WEST;
        lc.insets = new Insets(6, 0, 6, 14);
        panel.add(boldLabel(label), lc);

        GridBagConstraints ic = new GridBagConstraints();
        ic.gridx = 1;
        ic.gridy = row;
        ic.weightx = 1.0;
        ic.fill = GridBagConstraints.HORIZONTAL;
        ic.insets = new Insets(6, 0, 6, 0);
        panel.add(input, ic);
    }

    private static ListCellRenderer<Object> nameRenderer() {
        return new DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focus) {
                Object label = value instanceof Unit u ? u.getName()
                        : value instanceof FoodCategory c ? c.getName() : value;
                return super.getListCellRendererComponent(list, label, index, selected, focus);
            }
        };
    }
}
