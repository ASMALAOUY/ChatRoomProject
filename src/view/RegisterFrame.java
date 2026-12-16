package view;

import client.ChatClient;

import javax.swing.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class RegisterFrame extends JFrame {

    private final ChatClient client;
    private final LoginFrame parent;
    private final RoundedTextField userField = new RoundedTextField("Choisissez un nom d'utilisateur");
    private final RoundedPasswordField passField = new RoundedPasswordField("Mot de passe (4 caractères min.)");
    private final RoundedPasswordField confirmField = new RoundedPasswordField("Confirmez le mot de passe");

    public RegisterFrame(ChatClient client, LoginFrame parent) {
        super("Chat Room - Inscription");
        this.client = client;
        this.parent = parent;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        RoundedButton okBtn = new RoundedButton("S'inscrire", RoundedButton.Style.PRIMARY);
        RoundedButton cancelBtn = new RoundedButton("Retour à la connexion", RoundedButton.Style.SECONDARY);

        JPanel form = Theme.formPanel();
        form.add(Theme.row(Theme.title("Créer un compte")));
        form.add(Box.createVerticalStrut(4));
        form.add(Theme.row(Theme.muted("Rejoignez la discussion en quelques secondes")));
        form.add(Box.createVerticalStrut(24));
        form.add(Theme.row(Theme.fieldLabel("Nom d'utilisateur")));
        form.add(Box.createVerticalStrut(5));
        form.add(Theme.row(userField));
        form.add(Box.createVerticalStrut(14));
        form.add(Theme.row(Theme.fieldLabel("Mot de passe")));
        form.add(Box.createVerticalStrut(5));
        form.add(Theme.row(passField));
        form.add(Box.createVerticalStrut(14));
        form.add(Theme.row(Theme.fieldLabel("Confirmation")));
        form.add(Box.createVerticalStrut(5));
        form.add(Theme.row(confirmField));
        form.add(Box.createVerticalStrut(24));
        form.add(Theme.row(okBtn));
        form.add(Box.createVerticalStrut(10));
        form.add(Theme.row(cancelBtn));

        setContentPane(new AuthPanel("Créez votre compte et retrouvez tous vos salons de discussion.", form));

        okBtn.addActionListener(e -> doRegister());
        confirmField.addActionListener(e -> doRegister());
        cancelBtn.addActionListener(e -> back(null));
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { back(null); }
        });

        client.setListener(this::onServerMessage);
        pack();
        setResizable(false);
        setLocationRelativeTo(null);
    }

    private void doRegister() {
        String user = userField.getText().trim();
        String pass = new String(passField.getPassword());
        String confirm = new String(confirmField.getPassword());
        if (user.isEmpty() || pass.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Remplissez tous les champs.");
        } else if (!pass.equals(confirm)) {
            JOptionPane.showMessageDialog(this, "Les mots de passe ne correspondent pas.");
        } else {
            client.send("REGISTER|" + user + "|" + pass);
        }
    }

    private void back(String username) {
        parent.attach(username);
        parent.setVisible(true);
        dispose();
    }

    private void onServerMessage(String line) {
        String[] p = line.split("\\|", 2);
        String arg = p.length > 1 ? p[1] : "";
        switch (p[0]) {
            case "REGISTER_OK" -> {
                JOptionPane.showMessageDialog(this, "Compte créé ! Vous pouvez vous connecter.");
                back(arg);
            }
            case "REGISTER_FAIL" -> JOptionPane.showMessageDialog(this, arg, "Inscription refusée", JOptionPane.WARNING_MESSAGE);
            case "DISCONNECTED" -> {
                JOptionPane.showMessageDialog(this, "Connexion au serveur perdue.", "Erreur", JOptionPane.ERROR_MESSAGE);
                back(null);
            }
            default -> { }
        }
    }
}