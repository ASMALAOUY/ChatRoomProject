package view;

import client.ChatClient;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/** Fenêtre de discussion d'un salon (bulles, liste des utilisateurs en ligne). */
public class ChatFrame extends JFrame {

    private final ChatClient client;
    private final String room;
    private final ChatView chatView = new ChatView();
    private final DefaultListModel<String> usersModel = new DefaultListModel<>();
    private final JLabel subtitle = new JLabel("0 en ligne");
    private final RoundedTextField inputField = new RoundedTextField("Message...  (double-clic sur un nom = message privé)");

    public ChatFrame(ChatClient client, String room) {
        super("Chat Room - #" + room);
        this.client = client;
        this.room = room;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        // ----- en-tête -----
        GradientPanel header = new GradientPanel(Theme.PRIMARY, Theme.ACCENT, true);
        header.setLayout(new BorderLayout());
        header.setBorder(BorderFactory.createEmptyBorder(16, 24, 16, 24));
        JLabel title = new JLabel("# " + room);
        title.setFont(Theme.font(Font.BOLD, 22));
        title.setForeground(Color.WHITE);
        subtitle.setFont(Theme.font(Font.PLAIN, 13));
        subtitle.setForeground(new Color(255, 255, 255, 215));
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(title);
        titles.add(subtitle);
        RoundedButton leaveBtn = new RoundedButton("Quitter le salon", RoundedButton.Style.GHOST);
        header.add(titles, BorderLayout.WEST);
        header.add(leaveBtn, BorderLayout.EAST);

        // ----- messages -----
        JScrollPane chatScroll = new JScrollPane(chatView);
        Theme.styleScroll(chatScroll);
        chatScroll.getViewport().setBackground(Theme.BG);
        chatScroll.getVerticalScrollBar().setUnitIncrement(24);

        // ----- utilisateurs en ligne -----
        JList<String> usersList = new JList<>(usersModel);
        usersList.setFixedCellHeight(36);
        usersList.setFocusable(false);
        usersList.setBackground(Theme.CARD);
        usersList.setCellRenderer(new UserRenderer(client.getUsername()));
        usersList.setToolTipText("Double-clic pour écrire en privé");
        usersList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() != 2) return;
                int idx = usersList.locationToIndex(e.getPoint());
                if (idx < 0) return;
                String u = usersModel.get(idx);
                if (u.equals(client.getUsername())) return;
                inputField.setText("/pm " + u + " ");
                inputField.requestFocusInWindow();
                inputField.setCaretPosition(inputField.getText().length());
            }
        });
        JLabel usersTitle = new JLabel("EN LIGNE");
        usersTitle.setFont(Theme.font(Font.BOLD, 11));
        usersTitle.setForeground(Theme.MUTED);
        usersTitle.setBorder(BorderFactory.createEmptyBorder(16, 18, 8, 18));
        JScrollPane usersScroll = new JScrollPane(usersList);
        Theme.styleScroll(usersScroll);
        usersScroll.getViewport().setBackground(Theme.CARD);
        JPanel side = new JPanel(new BorderLayout());
        side.setBackground(Theme.CARD);
        side.setPreferredSize(new Dimension(200, 0));
        side.setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, Theme.BORDER));
        side.add(usersTitle, BorderLayout.NORTH);
        side.add(usersScroll, BorderLayout.CENTER);

        // ----- zone de saisie -----
        RoundedButton sendBtn = new RoundedButton("Envoyer", RoundedButton.Style.PRIMARY);
        JPanel inputBar = new JPanel(new BorderLayout(10, 0));
        inputBar.setBackground(Theme.CARD);
        inputBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        inputBar.add(inputField, BorderLayout.CENTER);
        inputBar.add(sendBtn, BorderLayout.EAST);

        JPanel root = new JPanel(new BorderLayout());
        root.add(header, BorderLayout.NORTH);
        root.add(chatScroll, BorderLayout.CENTER);
        root.add(side, BorderLayout.EAST);
        root.add(inputBar, BorderLayout.SOUTH);
        setContentPane(root);

        sendBtn.addActionListener(e -> sendMessage());
        inputField.addActionListener(e -> sendMessage());
        leaveBtn.addActionListener(e -> leaveRoom());
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { quitApplication(); }
        });

        client.setListener(this::onServerMessage);
        setSize(920, 620);
        setMinimumSize(new Dimension(700, 460));
        setLocationRelativeTo(null);
        SwingUtilities.invokeLater(inputField::requestFocusInWindow);
    }

    private static boolean isPmCommand(String lower) {
        return lower.equals("/pm") || lower.startsWith("/pm ") || lower.equals("/w") || lower.startsWith("/w ");
    }

    private void sendMessage() {
        String text = inputField.getText().trim();
        if (text.isEmpty()) return;

        if (isPmCommand(text.toLowerCase())) {
            // /pm nom message
            int firstSpace = text.indexOf(' ');
            String rest = firstSpace < 0 ? "" : text.substring(firstSpace + 1).trim();
            int sp = rest.indexOf(' ');
            if (sp <= 0 || rest.substring(sp + 1).trim().isEmpty()) {
                chatView.addSystem("Usage : /pm nom_utilisateur message");
            } else {
                client.send("PM|" + rest.substring(0, sp) + "|" + rest.substring(sp + 1).trim());
            }
        } else {
            client.send("MSG|" + text);
        }
        inputField.setText("");
    }

    private void leaveRoom() {
        client.send("LEAVE");
        new RoomFrame(client).setVisible(true);
        dispose();
    }

    private void quitApplication() {
        client.send("LOGOUT");
        client.close();
        dispose();
        System.exit(0);
    }

    private void onServerMessage(String line) {
        String[] p = line.split("\\|", 5);
        switch (p[0]) {
            case "MSG" -> {
                if (p.length == 5 && p[1].equals(room)) {
                    boolean mine = p[2].equals(client.getUsername());
                    chatView.addMessage(p[2], p[3], p[4], mine);
                }
            }
            case "PMSG" -> {
                if (p.length == 5) {
                    boolean mine = p[1].equals(client.getUsername());
                    chatView.addPrivate(mine ? p[2] : p[1], p[3], p[4], mine);
                }
            }
            case "SYS" -> {
                String[] s = line.split("\\|", 3);
                if (s.length == 3 && s[1].equals(room)) chatView.addSystem(s[2]);
            }
            case "USERS" -> {
                String[] s = line.split("\\|", 3);
                if (s.length == 3 && s[1].equals(room)) {
                    usersModel.clear();
                    for (String u : s[2].split(",")) if (!u.isEmpty()) usersModel.addElement(u);
                    subtitle.setText(usersModel.size() + (usersModel.size() > 1 ? " personnes en ligne" : " personne en ligne"));
                }
            }
            case "ERROR" -> chatView.addSystem(p.length > 1 ? p[1] : "Erreur");
            case "DISCONNECTED" -> {
                JOptionPane.showMessageDialog(this, "Connexion au serveur perdue.", "Erreur", JOptionPane.ERROR_MESSAGE);
                client.close();
                dispose();
                new LoginFrame().setVisible(true);
            }
            default -> { }
        }
    }

    /** Pastille verte + nom de l'utilisateur. */
    private static class UserRenderer extends JPanel implements ListCellRenderer<String> {
        private final String me;
        private String name = "";

        UserRenderer(String me) {
            this.me = me;
            setOpaque(false);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends String> list, String value,
                                                      int index, boolean isSelected, boolean cellHasFocus) {
            name = value;
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int h = getHeight();
            g2.setColor(Theme.ONLINE);
            g2.fillOval(18, h / 2 - 4, 9, 9);
            boolean isMe = name.equals(me);
            g2.setFont(Theme.font(isMe ? Font.BOLD : Font.PLAIN, 14));
            g2.setColor(Theme.TEXT);
            FontMetrics fm = g2.getFontMetrics();
            String text = isMe ? name + " (vous)" : name;
            g2.drawString(text, 36, (h - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }
}