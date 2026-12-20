package foodbridge.views.donor;

import java.awt.BorderLayout;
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
import foodbridge.models.lookups.Area;
import foodbridge.models.lookups.FoodCategory;
import foodbridge.models.lookups.Unit;
import foodbridge.models.users.Donor;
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

    private final JTextField amountField = new JTextField(14);
    private final JComboBox<String> methodBox = new JComboBox<>(MoneyDonation.METHODS.toArray(new String[0]));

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
        WindowManager.positionWindow(dialog, 960, 620, 820, 520);
    }

    @Override
    public void show() {
        try {
            itemUnit.removeAllItems();
            itemCategory.removeAllItems();
            areaBox.removeAllItems();
            for (Unit u : donationController.listUnits()) {
                itemUnit.addItem(u);
            }
            for (FoodCategory c : donationController.listFoodCategories()) {
                itemCategory.addItem(c);
            }
            for (Area a : donationController.listAreas()) {
                areaBox.addItem(a);
                if (donor.getArea() != null && donor.getArea().getId() == a.getId()) {
                    areaBox.setSelectedItem(a);
                }
            }
        } catch (RuntimeException ex) {
            Dialogs.error(dialog, "Cannot Load Form", ex.getMessage());
            return;
        }
        dialog.setVisible(true);
    }

    private JPanel moneyPanel() {
        UITheme.styleInput(amountField);
        UITheme.styleInput(methodBox);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        addRow(form, 0, "Amount", amountField);
        addRow(form, 1, "Payment method", methodBox);

        JButton save = UITheme.primaryButton("Save money donation");
        save.addActionListener(e -> {
            try {
                DonationDetails details = new DonationDetails();
                details.setDonor(donor);
                details.setAmount(new BigDecimal(amountField.getText().trim()));
                details.setMethod((String) methodBox.getSelectedItem());
                int id = donationController.createDonation("money", details);
                Dialogs.success(dialog, "Donation Saved",
                        "Money donation #" + id + " saved (Posted, unpaid).\nYou can pay it from 'My donations'.");
                dialog.dispose();
            } catch (NumberFormatException ex) {
                Dialogs.error(dialog, "Invalid Amount", "Enter a valid amount, e.g. 500.");
            } catch (RuntimeException ex) {
                Dialogs.error(dialog, "Cannot Save", ex.getMessage());
            }
        });

        JPanel card = UITheme.titledCard("Monetary Contribution", form);
        card.add(UITheme.actionBar(save), BorderLayout.SOUTH);

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setBackground(UITheme.BG_APP);
        wrap.setBorder(new EmptyBorder(14, 0, 0, 0));
        wrap.add(card, BorderLayout.NORTH);
        return wrap;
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
            details.setItems(items);
            details.setExpiryDate(expiryField.getDate());
            details.setArea((Area) areaBox.getSelectedItem());
            details.setPickupWindow(pickupField.getText().isBlank() ? null : pickupField.getText().trim());
            int id = donationController.createDonation("food", details);
            Dialogs.success(dialog, "Donation Saved",
                    "Food donation #" + id + " saved with " + items.size() + " item(s).");
            dialog.dispose();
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
