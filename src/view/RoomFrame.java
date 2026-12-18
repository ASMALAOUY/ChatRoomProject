package view;

import client.ChatClient;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Liste des salons + tous les utilisateurs (messages privés, même hors ligne) + déconnexion. */
public class RoomFrame extends JFrame {

    /** Un compte et son état (en ligne / hors ligne). */
    private record Contact(String name, boolean online) { }

    private final ChatClient client;
    private final DefaultListModel<String> model = new DefaultListModel<>();
    private final JList<String> roomList = new JList<>(model);
    private final DefaultListModel<Contact> usersModel = new DefaultListModel<>();
    private final JList<Contact> usersList = new JList<>(usersModel);

    public RoomFrame(ChatClient client) {
        super("Chat Room - Salons");
        this.client = client;
        PrivateChats.ensureInstalled(client);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        // ----- barre du haut -----
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(Theme.CARD);
        topBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(14, 26, 14, 26)));
        JLabel brand = new JLabel("Chat Room");
        brand.setFont(Theme.font(Font.BOLD, 22));
        brand.setForeground(Theme.PRIMARY_SOFT);
        JLabel who = new JLabel(client.getUsername());
        who.setFont(Theme.font(Font.BOLD, 13));
        who.setForeground(Theme.TEXT);
        RoundedButton logoutBtn = new RoundedButton("Déconnexion", RoundedButton.Style.GHOST);
        logoutBtn.setBorder(BorderFactory.createEmptyBorder(7, 16, 7, 16));
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        right.setOpaque(false);
        right.add(who);
        right.add(logoutBtn);
        topBar.add(brand, BorderLayout.WEST);
        topBar.add(right, BorderLayout.EAST);

        // ----- cartes d'action -----
        ActionCard createCard = new ActionCard("Créer un salon", true, this::createRoom);
        ActionCard joinCard = new ActionCard("Rejoindre un salon", false, this::joinSelected);
        JPanel cards = new JPanel(new GridLayout(1, 2, 16, 0));
        cards.setOpaque(false);
        cards.add(createCard);
        cards.add(joinCard);
        cards.setPreferredSize(new Dimension(0, 118));

        // ----- liste des salons -----
        roomList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        roomList.setBackground(Theme.CARD);
        roomList.setFixedCellHeight(52);
        roomList.setCellRenderer(new RoomRenderer());
        JScrollPane roomScroll = new JScrollPane(roomList);
        Theme.styleScroll(roomScroll);
        roomScroll.getViewport().setBackground(Theme.CARD);

        // ----- liste de tous les utilisateurs -----
        usersList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        usersList.setBackground(Theme.CARD);
        usersList.setFixedCellHeight(48);
        usersList.setCellRenderer(new ContactRenderer());
        usersList.setToolTipText("Double-clic pour envoyer un message privé");
        JScrollPane usersScroll = new JScrollPane(usersList);
        Theme.styleScroll(usersScroll);
        usersScroll.getViewport().setBackground(Theme.CARD);

        RoundedButton dmBtn = new RoundedButton("Message privé", RoundedButton.Style.SECONDARY);
        dmBtn.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));

        JPanel roomsSection = section("Vos salons", null, roomScroll);
        JPanel usersSection = section("Utilisateurs", dmBtn, usersScroll);
        usersSection.setPreferredSize(new Dimension(0, 250));

        JPanel center = new JPanel(new BorderLayout(0, 16));
        center.setBackground(Theme.BG);
        center.setBorder(BorderFactory.createEmptyBorder(22, 26, 24, 26));
        center.add(cards, BorderLayout.NORTH);
        center.add(roomsSection, BorderLayout.CENTER);
        center.add(usersSection, BorderLayout.SOUTH);

        JPanel root = new JPanel(new BorderLayout());
        root.add(topBar, BorderLayout.NORTH);
        root.add(center, BorderLayout.CENTER);
        setContentPane(root);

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
        client.send("CONTACTS");

        setSize(560, 800);
        setMinimumSize(new Dimension(500, 700));
        setLocationRelativeTo(null);
    }

    /** Carte blanche avec un titre (et un bouton optionnel à droite) au-dessus du contenu. */
    private static JPanel section(String title, JComponent action, JComponent content) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Theme.CARD);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(14, 16, 10, 16)));
        JLabel l = new JLabel(title);
        l.setFont(Theme.font(Font.BOLD, 16));
        l.setForeground(Theme.TEXT);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
        head.add(l, BorderLayout.WEST);
        if (action != null) head.add(action, BorderLayout.EAST);
        p.add(head, BorderLayout.NORTH);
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
        Contact c = usersList.getSelectedValue();
        if (c == null) {
            JOptionPane.showMessageDialog(this, "Sélectionnez d'abord un utilisateur dans la liste.");
            return;
        }
        PrivateChats.open(c.name());
    }

    private void logout() {
        client.send("LOGOUT");
        client.close();
        dispose();
        new LoginFrame().setVisible(true);
    }

    private void updateContacts(String data) {
        Contact selected = usersList.getSelectedValue();
        List<Contact> list = new ArrayList<>();
        if (!data.isEmpty()) {
            for (String item : data.split(",")) {
                int i = item.lastIndexOf(':');
                if (i <= 0) continue;
                String name = item.substring(0, i);
                boolean online = item.endsWith(":1");
                if (!name.equals(client.getUsername())) list.add(new Contact(name, online));
            }
        }
        // en ligne d'abord, puis ordre alphabétique
        list.sort(Comparator.comparing((Contact c) -> !c.online()).thenComparing(c -> c.name().toLowerCase()));
        usersModel.clear();
        for (Contact c : list) usersModel.addElement(c);
        if (selected != null) {
            for (int i = 0; i < usersModel.size(); i++) {
                if (usersModel.get(i).name().equals(selected.name())) {
                    usersList.setSelectedIndex(i);
                    break;
                }
            }
        }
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
            case "CONTACTS" -> updateContacts(arg);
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

    /** Grande carte cliquable (icône + libellé), comme "Create a room / Join a room". */
    private static class ActionCard extends JPanel {
        private final String label;
        private final boolean plus;
        private boolean hover;

        ActionCard(String label, boolean plus, Runnable action) {
            this.label = label;
            this.plus = plus;
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                @Override public void mouseClicked(MouseEvent e) { action.run(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g2.setColor(hover ? Theme.PRIMARY_LIGHT : Theme.SURFACE);
            g2.fillRoundRect(0, 0, w - 1, h - 1, 14, 14);
            g2.setColor(hover ? Theme.PRIMARY : Theme.BORDER);
            g2.drawRoundRect(0, 0, w - 1, h - 1, 14, 14);

            int cx = w / 2, iy = 24;
            g2.setColor(Theme.PRIMARY);
            g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            if (plus) {
                g2.drawLine(cx - 9, iy + 10, cx + 9, iy + 10);
                g2.drawLine(cx, iy + 1, cx, iy + 19);
            } else {
                g2.drawRoundRect(cx - 2, iy, 12, 22, 3, 3);               // la porte
                g2.drawLine(cx - 14, iy + 11, cx + 2, iy + 11);           // la flèche
                g2.drawLine(cx - 6, iy + 6, cx + 2, iy + 11);
                g2.drawLine(cx - 6, iy + 16, cx + 2, iy + 11);
            }

            g2.setFont(Theme.font(Font.PLAIN, 15));
            g2.setColor(Theme.TEXT);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(label, (w - fm.stringWidth(label)) / 2, h - 28 + fm.getAscent() / 2);
            g2.dispose();
        }
    }

    /** Une ligne par salon : pastille "#" colorée, nom, et "Rejoindre" à droite. */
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

            if (selected) {
                g2.setColor(Theme.PRIMARY_LIGHT);
                g2.fillRoundRect(0, 2, w, h - 4, 10, 10);
            } else {
                g2.setColor(Theme.BORDER);
                g2.drawLine(0, h - 1, w, h - 1);
            }

            int d = 32, cy = (h - d) / 2;
            g2.setColor(Theme.avatarColor(name));
            g2.fillOval(10, cy, d, d);
            g2.setColor(Color.WHITE);
            g2.setFont(Theme.font(Font.BOLD, 15));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString("#", 10 + (d - fm.stringWidth("#")) / 2, cy + (d - fm.getHeight()) / 2 + fm.getAscent());

            g2.setColor(Theme.TEXT);
            g2.setFont(Theme.font(Font.BOLD, 14));
            fm = g2.getFontMetrics();
            g2.drawString(name, 54, (h - fm.getHeight()) / 2 + fm.getAscent());

            String tag = selected ? "Rejoindre" : "Salon public";
            g2.setFont(Theme.font(Font.PLAIN, 12));
            g2.setColor(selected ? Theme.PRIMARY_SOFT : Theme.MUTED);
            fm = g2.getFontMetrics();
            g2.drawString(tag, w - 12 - fm.stringWidth(tag), (h - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    /** Une ligne par utilisateur : avatar + pastille (verte = en ligne, grise = hors ligne) + nom + état. */
    private static class ContactRenderer extends JPanel implements ListCellRenderer<Contact> {
        private Contact contact = new Contact("", false);
        private boolean selected;

        ContactRenderer() { setOpaque(false); }

        @Override
        public Component getListCellRendererComponent(JList<? extends Contact> list, Contact value,
                                                      int index, boolean isSelected, boolean cellHasFocus) {
            contact = value;
            selected = isSelected;
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            Color bg = selected ? Theme.PRIMARY_LIGHT : Theme.CARD;

            if (selected) {
                g2.setColor(bg);
                g2.fillRoundRect(0, 2, w, h - 4, 10, 10);
            } else {
                g2.setColor(Theme.BORDER);
                g2.drawLine(0, h - 1, w, h - 1);
            }

            String name = contact.name();
            int d = 30, cy = (h - d) / 2;
            Theme.drawAvatar(g2, name, 10, cy, d);

            g2.setColor(contact.online() ? Theme.ONLINE : Theme.OFFLINE);   // pastille d'état
            g2.fillOval(10 + d - 9, cy + d - 9, 10, 10);
            g2.setColor(bg);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawOval(10 + d - 9, cy + d - 9, 10, 10);

            g2.setColor(contact.online() ? Theme.TEXT : Theme.MUTED);
            g2.setFont(Theme.font(Font.BOLD, 14));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(name, 54, (h - fm.getHeight()) / 2 + fm.getAscent());

            String state = contact.online() ? "en ligne" : "hors ligne";
            g2.setFont(Theme.font(Font.PLAIN, 12));
            g2.setColor(contact.online() ? Theme.PRIMARY_SOFT : Theme.MUTED);
            fm = g2.getFontMetrics();
            g2.drawString(state, w - 12 - fm.stringWidth(state), (h - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }
}