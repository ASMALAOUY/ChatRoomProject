package view;

import client.ChatClient;

import javax.swing.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

public class RegisterFrame extends JFrame {

    private static final DateTimeFormatter INPUT_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private final ChatClient client;
    private final LoginFrame parent;
    private final RoundedTextField userField = new RoundedTextField("Choisissez un nom d'utilisateur");
    private final RoundedTextField birthField = new RoundedTextField("JJ/MM/AAAA");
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
        form.add(Theme.row(Theme.muted("Réservé aux personnes de 18 ans ou plus")));
        form.add(Box.createVerticalStrut(22));
        form.add(Theme.row(Theme.fieldLabel("Nom d'utilisateur")));
        form.add(Box.createVerticalStrut(5));
        form.add(Theme.row(userField));
        form.add(Box.createVerticalStrut(12));
        form.add(Theme.row(Theme.fieldLabel("Date de naissance")));
        form.add(Box.createVerticalStrut(5));
        form.add(Theme.row(birthField));
        form.add(Box.createVerticalStrut(12));
        form.add(Theme.row(Theme.fieldLabel("Mot de passe")));
        form.add(Box.createVerticalStrut(5));
        form.add(Theme.row(passField));
        form.add(Box.createVerticalStrut(12));
        form.add(Theme.row(Theme.fieldLabel("Confirmation")));
        form.add(Box.createVerticalStrut(5));
        form.add(Theme.row(confirmField));
        form.add(Box.createVerticalStrut(22));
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
        String birthText = birthField.getText().trim();

        if (user.isEmpty() || pass.isEmpty() || birthText.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Remplissez tous les champs.");
            return;
        }
        LocalDate birth;
        try {
            birth = LocalDate.parse(birthText, INPUT_FORMAT);
        } catch (DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this, "Date invalide. Format attendu : JJ/MM/AAAA (ex : 25/03/2001).",
                    "Date de naissance", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (birth.isAfter(LocalDate.now())) {
            JOptionPane.showMessageDialog(this, "La date de naissance ne peut pas être dans le futur.",
                    "Date de naissance", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (Period.between(birth, LocalDate.now()).getYears() < 18) {
            JOptionPane.showMessageDialog(this, "Inscription réservée aux personnes de 18 ans ou plus.",
                    "Accès refusé", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!pass.equals(confirm)) {
            JOptionPane.showMessageDialog(this, "Les mots de passe ne correspondent pas.");
            return;
        }
        // Format : REGISTER|utilisateur|AAAA-MM-JJ|motdepasse
        client.send("REGISTER|" + user + "|" + birth + "|" + pass);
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