package view;

import client.ChatClient;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/** Liste des salons + utilisateurs en ligne (messages privés) + déconnexion. */
public class RoomFrame extends JFrame {

    private final ChatClient client;
    private final DefaultListModel<String> model = new DefaultListModel<>();
    private final JList<String> roomList = new JList<>(model);
    private final DefaultListModel<String> usersModel = new DefaultListModel<>();
    private final JList<String> usersList = new JList<>(usersModel);

    public RoomFrame(ChatClient client) {
        super("Chat Room - Salons");
        this.client = client;
        PrivateChats.ensureInstalled(client);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        // ----- en-tête -----
        GradientPanel header = new GradientPanel(Theme.PRIMARY, Theme.ACCENT, true);
        header.setLayout(new BorderLayout());
        header.setBorder(BorderFactory.createEmptyBorder(22, 26, 22, 26));
        JLabel title = new JLabel("Salons");
        title.setFont(Theme.font(Font.BOLD, 26));
        title.setForeground(Color.WHITE);
        JLabel who = new JLabel("Connecté en tant que " + client.getUsername());
        who.setFont(Theme.font(Font.PLAIN, 13));
        who.setForeground(new Color(255, 255, 255, 215));
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(title);
        titles.add(Box.createVerticalStrut(2));
        titles.add(who);
        header.add(titles, BorderLayout.WEST);

        // ----- liste des salons -----
        roomList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        roomList.setBackground(Theme.BG);
        roomList.setFixedCellHeight(60);
        roomList.setCellRenderer(new RoomRenderer());
        JScrollPane roomScroll = new JScrollPane(roomList);
        Theme.styleScroll(roomScroll);
        roomScroll.getViewport().setBackground(Theme.BG);

        // ----- liste des utilisateurs en ligne -----
        usersList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        usersList.setBackground(Theme.BG);
        usersList.setFixedCellHeight(50);
        usersList.setCellRenderer(new UserRowRenderer());
        usersList.setToolTipText("Double-clic pour envoyer un message privé");
        JScrollPane usersScroll = new JScrollPane(usersList);
        Theme.styleScroll(usersScroll);
        usersScroll.getViewport().setBackground(Theme.BG);
        usersScroll.setPreferredSize(new Dimension(0, 160));

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setBackground(Theme.BG);
        center.setBorder(BorderFactory.createEmptyBorder(16, 20, 8, 20));
        center.add(section("SALONS", roomScroll), BorderLayout.CENTER);
        center.add(section("EN LIGNE  -  double-clic pour un message privé", usersScroll), BorderLayout.SOUTH);

        // ----- boutons -----
        RoundedButton joinBtn = new RoundedButton("Rejoindre", RoundedButton.Style.PRIMARY);
        RoundedButton createBtn = new RoundedButton("Créer un salon", RoundedButton.Style.SECONDARY);
        RoundedButton dmBtn = new RoundedButton("Message privé", RoundedButton.Style.SECONDARY);
        RoundedButton logoutBtn = new RoundedButton("Déconnexion", RoundedButton.Style.DANGER);
        JPanel bar = new JPanel(new GridLayout(2, 2, 10, 10));
        bar.setBackground(Theme.BG);
        bar.setBorder(BorderFactory.createEmptyBorder(8, 20, 20, 20));
        bar.add(joinBtn);
        bar.add(createBtn);
        bar.add(dmBtn);
        bar.add(logoutBtn);

        JPanel root = new JPanel(new BorderLayout());
        root.add(header, BorderLayout.NORTH);
        root.add(center, BorderLayout.CENTER);
        root.add(bar, BorderLayout.SOUTH);
        setContentPane(root);

        joinBtn.addActionListener(e -> joinSelected());
        createBtn.addActionListener(e -> createRoom());
        dmBtn.addActionListener(e -> openPrivate());
        logoutBtn.addActionListener(e -> logout());
        roomList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) joinSelected();
            }
        });
        usersList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) openPrivate();
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { logout(); }
        });

        client.setListener(this::onServerMessage);
        client.send("ROOMS");
        client.send("ONLINE");

        setSize(520, 700);
        setMinimumSize(new Dimension(480, 620));
        setLocationRelativeTo(null);
    }

    private static JPanel section(String title, JComponent content) {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setOpaque(false);
        JLabel l = new JLabel(title);
        l.setFont(Theme.font(Font.BOLD, 11));
        l.setForeground(Theme.MUTED);
        p.add(l, BorderLayout.NORTH);
        p.add(content, BorderLayout.CENTER);
        return p;
    }

    private void joinSelected() {
        String room = roomList.getSelectedValue();
        if (room == null) {
            JOptionPane.showMessageDialog(this, "Sélectionnez un salon.");
            return;
        }
        client.send("JOIN|" + room);
    }

    private void createRoom() {
        String name = JOptionPane.showInputDialog(this, "Nom du nouveau salon :");
        if (name != null && !name.isBlank()) {
            client.send("CREATE|" + name.trim());
        }
    }

    private void openPrivate() {
        String user = usersList.getSelectedValue();
        if (user == null) {
            JOptionPane.showMessageDialog(this, "Sélectionnez d'abord un utilisateur dans la liste « En ligne ».");
            return;
        }
        PrivateChats.open(user);
    }

    private void logout() {
        client.send("LOGOUT");
        client.close();
        dispose();
        new LoginFrame().setVisible(true);
    }

    private void onServerMessage(String line) {
        String[] p = line.split("\\|", 2);
        String arg = p.length > 1 ? p[1] : "";
        switch (p[0]) {
            case "ROOMS" -> {
                String selected = roomList.getSelectedValue();
                model.clear();
                if (!arg.isEmpty()) {
                    for (String r : arg.split(",")) model.addElement(r);
                }
                if (selected != null) roomList.setSelectedValue(selected, true);
            }
            case "ONLINE" -> {
                String selected = usersList.getSelectedValue();
                usersModel.clear();
                if (!arg.isEmpty()) {
                    for (String u : arg.split(",")) {
                        if (!u.equals(client.getUsername())) usersModel.addElement(u);
                    }
                }
                if (selected != null) usersList.setSelectedValue(selected, true);
            }
            case "JOINED" -> {
                new ChatFrame(client, arg).setVisible(true);
                dispose();
            }
            case "ROOM_FAIL", "ERROR" -> JOptionPane.showMessageDialog(this, arg, "Erreur", JOptionPane.WARNING_MESSAGE);
            case "DISCONNECTED" -> {
                JOptionPane.showMessageDialog(this, "Connexion au serveur perdue.", "Erreur", JOptionPane.ERROR_MESSAGE);
                client.close();
                dispose();
                new LoginFrame().setVisible(true);
            }
            default -> { }
        }
    }

    /** Dessine chaque salon comme une carte avec un avatar "#". */
    private static class RoomRenderer extends JPanel implements ListCellRenderer<String> {
        private String name = "";
        private boolean selected;

        RoomRenderer() { setOpaque(false); }

        @Override
        public Component getListCellRendererComponent(JList<? extends String> list, String value,
                                                      int index, boolean isSelected, boolean cellHasFocus) {
            name = value;
            selected = isSelected;
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();

            g2.setColor(selected ? Theme.PRIMARY_LIGHT : Theme.CARD);
            g2.fillRoundRect(0, 3, w - 1, h - 7, 14, 14);
            g2.setColor(selected ? Theme.PRIMARY : Theme.BORDER);
            g2.drawRoundRect(0, 3, w - 1, h - 7, 14, 14);

            int d = 34, cy = (h - d) / 2;
            g2.setColor(Theme.PRIMARY);
            g2.fillOval(14, cy, d, d);
            g2.setColor(Color.WHITE);
            g2.setFont(Theme.font(Font.BOLD, 16));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString("#", 14 + (d - fm.stringWidth("#")) / 2, cy + (d - fm.getHeight()) / 2 + fm.getAscent());

            g2.setColor(Theme.TEXT);
            g2.setFont(Theme.font(Font.BOLD, 15));
            fm = g2.getFontMetrics();
            g2.drawString(name, 62, (h - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    /** Une ligne par utilisateur en ligne : avatar avec initiale + pastille verte + nom. */
    private static class UserRowRenderer extends JPanel implements ListCellRenderer<String> {
        private String name = "";
        private boolean selected;

        UserRowRenderer() { setOpaque(false); }

        @Override
        public Component getListCellRendererComponent(JList<? extends String> list, String value,
                                                      int index, boolean isSelected, boolean cellHasFocus) {
            name = value;
            selected = isSelected;
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();

            g2.setColor(selected ? Theme.PRIMARY_LIGHT : Theme.CARD);
            g2.fillRoundRect(0, 3, w - 1, h - 7, 14, 14);
            g2.setColor(selected ? Theme.PRIMARY : Theme.BORDER);
            g2.drawRoundRect(0, 3, w - 1, h - 7, 14, 14);

            int d = 30, cy = (h - d) / 2;
            g2.setColor(Theme.SURFACE);
            g2.fillOval(14, cy, d, d);
            g2.setColor(Theme.TEXT);
            g2.setFont(Theme.font(Font.BOLD, 14));
            FontMetrics fm = g2.getFontMetrics();
            String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
            g2.drawString(initial, 14 + (d - fm.stringWidth(initial)) / 2, cy + (d - fm.getHeight()) / 2 + fm.getAscent());

            g2.setColor(Theme.ONLINE);               // pastille "en ligne"
            g2.fillOval(14 + d - 9, cy + d - 9, 10, 10);
            g2.setColor(selected ? Theme.PRIMARY_LIGHT : Theme.CARD);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawOval(14 + d - 9, cy + d - 9, 10, 10);

            g2.setColor(Theme.TEXT);
            g2.setFont(Theme.font(Font.BOLD, 14));
            fm = g2.getFontMetrics();
            g2.drawString(name, 58, (h - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }
}