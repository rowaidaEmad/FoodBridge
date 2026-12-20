package foodbridge.views.beneficiary;

import java.awt.BorderLayout;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import foodbridge.controllers.BeneficiaryController;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/** Beneficiary self-service for householdSize and needs fields. */
public class BeneficiaryProfileView extends ModuleView {
    private final BeneficiaryController controller;
    private final JLabel name = new JLabel();
    private final JTextField household = new JTextField();
    private final JTextArea needs = new JTextArea(5, 25);

    public BeneficiaryProfileView(BeneficiaryController controller) {
        super("FoodBridge - My beneficiary profile", 680, 460);
        this.controller = controller;
        name.setFont(UITheme.FONT_SECTION);
        needs.setLineWrap(true);
        needs.setWrapStyleWord(true);
        UITheme.styleInput(needs);

        JPanel form = form();
        field(form, "Name", name);
        field(form, "Household size", household);
        field(form, "Needs", scroll(needs));

        JPanel card = UITheme.titledCard("Household Profile", form);
        card.add(UITheme.actionBar(
                ghostButton("Refresh", this::refresh),
                primaryButton("Save", this::save)), BorderLayout.SOUTH);
        content.add(card, BorderLayout.CENTER);
    }

    @Override
    protected void refresh() {
        task(controller::getProfile, b -> {
            name.setText(b.getName());
            household.setText(b.getHouseholdSize() > 0 ? String.valueOf(b.getHouseholdSize()) : "1");
            needs.setText(b.getNeeds());
        });
    }

    private void save() {
        int size = Integer.parseInt(household.getText().trim());
        String text = needs.getText();
        task(() -> {
            controller.updateProfile(size, text);
            return true;
        }, saved -> message("Profile saved."));
    }
}
