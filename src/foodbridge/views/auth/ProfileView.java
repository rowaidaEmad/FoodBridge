package foodbridge.views.auth;

import java.awt.BorderLayout;

import javax.swing.JPanel;
import javax.swing.JTextField;

import foodbridge.controllers.UserController;
import foodbridge.models.users.User;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/**
 * Contact details editor for the logged-in user; talks only to UserController.
 */
public class ProfileView extends ModuleView {
    private final UserController userController;
    private final User user;
    private final JTextField email = new JTextField(24);
    private final JTextField phone = new JTextField(24);
    private final JTextField address = new JTextField(24);

    public ProfileView(UserController userController, User user) {
        super("FoodBridge - Contact details", 640, 420);
        this.userController = userController;
        this.user = user;

        JPanel form = form();
        field(form, "Email", email);
        field(form, "Phone", phone);
        field(form, "Address", address);

        JPanel card = UITheme.titledCard("Contact Information", form);
        card.add(UITheme.actionBar(primaryButton("Save", this::save)), BorderLayout.SOUTH);
        content.add(card, BorderLayout.NORTH);
    }

    @Override
    protected void refresh() {
        email.setText(user.getEmail());
        phone.setText(user.getPhone());
        address.setText(user.getAddress());
    }

    private void save() {
        String newEmail = email.getText().trim();
        String newPhone = phone.getText().trim();
        String newAddress = address.getText().trim();
        task(() -> {
            userController.changeEmail(user.getId(), newEmail);
            userController.updateContactInfo(user.getId(), newPhone, newAddress);
            return true;
        }, saved -> {
            user.changeEmail(newEmail);
            user.updateContactInfo(newPhone, newAddress);
            message("Your details were saved.");
        });
    }
}
