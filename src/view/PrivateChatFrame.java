package view;

import client.ChatClient;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/** Fenêtre de discussion privée avec un utilisateur. */
public class PrivateChatFrame extends JFrame {

    private final ChatClient client;
    private final String other;
    private final PrivateChats owner;
    private final ChatView chatView = new ChatView();
    private final RoundedTextField input = new RoundedTextField("Écrivez un message privé...");

    PrivateChatFrame(ChatClient client, String other, PrivateChats owner) {
        super("Message privé - " + other);
        this.client = client;
        this.other = other;
        this.owner = owner;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        // ----- en-tête -----
        JPanel header = Theme.headerPanel();
        JLabel title = new JLabel(other);
        title.setFont(Theme.font(Font.BOLD, 20));
        title.setForeground(Theme.TEXT);
        JLabel sub = new JLabel("Conversation privée");
        sub.setFont(Theme.font(Font.PLAIN, 13));
        sub.setForeground(Theme.MUTED);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(title);
        titles.add(sub);
        header.add(titles, BorderLayout.WEST);

        // ----- messages -----
        JScrollPane scroll = new JScrollPane(chatView);
        Theme.styleScroll(scroll);
        scroll.getViewport().setBackground(Theme.CARD);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        chatView.addSystem("Conversation privée avec " + other);

        // ----- saisie -----
        RoundedButton sendBtn = new RoundedButton("Envoyer", RoundedButton.Style.PRIMARY);
        JPanel inputBar = new JPanel(new BorderLayout(10, 0));
        inputBar.setBackground(Theme.CARD);
        inputBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        inputBar.add(input, BorderLayout.CENTER);
        inputBar.add(sendBtn, BorderLayout.EAST);

        JPanel root = new JPanel(new BorderLayout());
        root.add(header, BorderLayout.NORTH);
        root.add(scroll, BorderLayout.CENTER);
        root.add(inputBar, BorderLayout.SOUTH);
        setContentPane(root);

        sendBtn.addActionListener(e -> send());
        input.addActionListener(e -> send());
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                owner.frameClosed(other);
                dispose();
            }
        });

        setSize(480, 560);
        setMinimumSize(new Dimension(400, 400));
        setLocationRelativeTo(null);
        SwingUtilities.invokeLater(input::requestFocusInWindow);
    }

    void addMessage(String sender, String time, String text, boolean mine) {
        chatView.addMessage(sender, time, text, mine);
    }

    void addSystem(String text) {
        chatView.addSystem(text);
    }

    private void send() {
        String text = input.getText().trim();
        if (text.isEmpty()) return;
        client.send("PM|" + other + "|" + text);
        input.setText("");
    }
}