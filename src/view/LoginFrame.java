package view;

import client.ChatClient;
import server.ChatServer;

import javax.swing.*;
import java.io.IOException;

public class LoginFrame extends JFrame {

    private final RoundedTextField hostField = new RoundedTextField("Adresse du serveur");
    private final RoundedTextField userField = new RoundedTextField("Nom d'utilisateur");
    private final RoundedPasswordField passField = new RoundedPasswordField("Mot de passe");
    private ChatClient client;

    public LoginFrame() {
        super("Chat Room - Connexion");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        hostField.setText("localhost");

        RoundedButton loginBtn = new RoundedButton("Se connecter", RoundedButton.Style.PRIMARY);
        RoundedButton registerBtn = new RoundedButton("Créer un compte", RoundedButton.Style.SECONDARY);

        JPanel form = Theme.formPanel();
        form.add(Theme.row(Theme.title("Connexion")));
        form.add(Box.createVerticalStrut(4));
        form.add(Theme.row(Theme.muted("Entrez vos identifiants pour continuer")));
        form.add(Box.createVerticalStrut(24));
        form.add(Theme.row(Theme.fieldLabel("Serveur")));
        form.add(Box.createVerticalStrut(5));
        form.add(Theme.row(hostField));
        form.add(Box.createVerticalStrut(14));
        form.add(Theme.row(Theme.fieldLabel("Nom d'utilisateur")));
        form.add(Box.createVerticalStrut(5));
        form.add(Theme.row(userField));
        form.add(Box.createVerticalStrut(14));
        form.add(Theme.row(Theme.fieldLabel("Mot de passe")));
        form.add(Box.createVerticalStrut(5));
        form.add(Theme.row(passField));
        form.add(Box.createVerticalStrut(24));
        form.add(Theme.row(loginBtn));
        form.add(Box.createVerticalStrut(10));
        form.add(Theme.row(registerBtn));

        setContentPane(new AuthPanel("Discutez en temps réel avec vos amis dans des salons ouverts à tous.", form));

        loginBtn.addActionListener(e -> doLogin());
        passField.addActionListener(e -> doLogin());
        registerBtn.addActionListener(e -> openRegister());

        pack();
        setResizable(false);
        setLocationRelativeTo(null);
    }

    private boolean ensureConnected() {
        if (client != null && client.isConnected()) {
            client.setListener(this::onServerMessage);
            return true;
        }
        try {
            client = new ChatClient(hostField.getText().trim(), ChatServer.PORT);
            client.setListener(this::onServerMessage);
            client.connect();
            return true;
        } catch (IOException ex) {
            client = null;
            JOptionPane.showMessageDialog(this, "Impossible de joindre le serveur :\n" + ex.getMessage(),
                    "Erreur", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    private void doLogin() {
        String user = userField.getText().trim();
        String pass = new String(passField.getPassword());
        if (user.isEmpty() || pass.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Remplissez tous les champs.");
            return;
        }
        if (ensureConnected()) {
            client.send("LOGIN|" + user + "|" + pass);
        }
    }

    private void openRegister() {
        if (ensureConnected()) {
            new RegisterFrame(client, this).setVisible(true);
            setVisible(false);
        }
    }

    /** Appelé par RegisterFrame quand elle se ferme. */
    void attach(String username) {
        if (client != null) client.setListener(this::onServerMessage);
        if (username != null) userField.setText(username);
        passField.setText("");
    }

    private void onServerMessage(String line) {
        String[] p = line.split("\\|", 2);
        String arg = p.length > 1 ? p[1] : "";
        switch (p[0]) {
            case "LOGIN_OK" -> {
                client.setUsername(arg);
                new RoomFrame(client).setVisible(true);
                dispose();
            }
            case "LOGIN_FAIL" -> JOptionPane.showMessageDialog(this, arg, "Connexion refusée", JOptionPane.WARNING_MESSAGE);
            case "DISCONNECTED" -> {
                client = null;
                JOptionPane.showMessageDialog(this, "Connexion au serveur perdue.", "Erreur", JOptionPane.ERROR_MESSAGE);
            }
            default -> { }
        }
    }
}