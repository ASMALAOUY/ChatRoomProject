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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fenêtre principale, large et en 3 colonnes :
 *   GAUCHE : salons + tous les utilisateurs (cliquer sur un nom = conversation privée)
 *   CENTRE : la discussion (salon OU message privé), vos messages à droite en bordeaux, ceux des autres à gauche en gris
 *   DROITE : les utilisateurs présents dans le salon
 */
public class RoomFrame extends JFrame {

    /** Un compte et son état (en ligne / hors ligne). */
    private record Contact(String name, boolean online) { }

    private final ChatClient client;

    private final DefaultListModel<String> roomsModel = new DefaultListModel<>();
    private final JList<String> roomList = new JList<>(roomsModel);
    private final DefaultListModel<Contact> contactsModel = new DefaultListModel<>();
    private final JList<Contact> contactsList = new JList<>(contactsModel);
    private final DefaultListModel<String> membersModel = new DefaultListModel<>();
    private final JList<String> membersList = new JList<>(membersModel);

    private final ChatView chatView = new ChatView();            // discussion du salon
    private JScrollPane roomChatScroll;
    private final RoundedTextField inputField =
            new RoundedTextField("Écrivez un message...");
    private final JLabel titleLabel = new JLabel("Chat Room");
    private final JLabel subtitleLabel = new JLabel("Choisissez un salon pour commencer");
    private final RoundedButton leaveBtn = new RoundedButton("Quitter le salon", RoundedButton.Style.GHOST);
    private final CardLayout cards = new CardLayout();
    private final JPanel stack = new JPanel(cards);

    // conversations privées : une vue (bulles) par interlocuteur, gardée en mémoire
    private final Map<String, ChatView> pmViews = new HashMap<>();
    private final Map<String, JScrollPane> pmScrolls = new HashMap<>();
    private final Map<String, Integer> unread = new HashMap<>();   // messages privés non lus

    private String currentRoom;   // salon rejoint (null = aucun)
    private String currentPm;     // conversation privée affichée (null = on affiche le salon)

    public RoomFrame(ChatClient client) {
        super("Chat Room");
        this.client = client;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout());
        root.add(buildSidebar(), BorderLayout.WEST);
        root.add(buildCenter(), BorderLayout.CENTER);
        root.add(buildMembersPanel(), BorderLayout.EAST);
        setContentPane(root);

        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { quitApplication(); }
        });

        client.setListener(this::onServerMessage);
        client.setPmListener(this::onPmLine);
        client.send("ROOMS");
        client.send("CONTACTS");

        setSize(1180, 740);
        setMinimumSize(new Dimension(920, 560));
        setLocationRelativeTo(null);
    }

    private static String key(String name) { return name.toLowerCase(); }

    // =====================================================================
    //  Colonne de gauche : salons + utilisateurs
    // =====================================================================
    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(Theme.CARD);
        sidebar.setPreferredSize(new Dimension(300, 0));
        sidebar.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.BORDER));

        // --- en-tête : nom de l'application ---
        JLabel brand = new JLabel("Chat Room");
        brand.setFont(Theme.font(Font.BOLD, 22));
        brand.setForeground(Theme.PRIMARY_SOFT);
        JPanel head = new JPanel(new BorderLayout());
        head.setBackground(Theme.CARD);
        head.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(16, 20, 16, 20)));
        head.add(brand, BorderLayout.WEST);

        // --- salons ---
        disableSelection(roomList);
        roomList.setBackground(Theme.CARD);
        roomList.setFixedCellHeight(48);
        roomList.setCellRenderer(new RoomRenderer());
        roomList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                String room = itemAt(roomList, e);
                if (room == null) return;
                if (room.equals(currentRoom)) {
                    if (currentPm != null) showRoomView();      // retour du privé vers le salon
                } else {
                    client.send("JOIN|" + room);
                }
            }
        });
        JScrollPane roomScroll = new JScrollPane(roomList);
        Theme.styleScroll(roomScroll);
        roomScroll.getViewport().setBackground(Theme.CARD);

        RoundedButton addRoomBtn = new RoundedButton("+ Créer", RoundedButton.Style.SECONDARY);
        addRoomBtn.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 12));
        addRoomBtn.addActionListener(e -> createRoom());

        // --- tous les utilisateurs ---
        disableSelection(contactsList);
        contactsList.setBackground(Theme.CARD);
        contactsList.setFixedCellHeight(46);
        contactsList.setCellRenderer(new ContactRenderer());
        contactsList.setToolTipText("Cliquez pour écrire en privé");
        contactsList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                Contact c = itemAt(contactsList, e);
                if (c != null) openPm(c.name());
            }
        });
        JScrollPane contactsScroll = new JScrollPane(contactsList);
        Theme.styleScroll(contactsScroll);
        contactsScroll.getViewport().setBackground(Theme.CARD);

        JPanel roomsSection = sidebarSection("Salons", addRoomBtn, roomScroll);
        roomsSection.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER));
        JPanel usersSection = sidebarSection("Utilisateurs", null, contactsScroll);

        JPanel lists = new JPanel(new GridLayout(2, 1));
        lists.setOpaque(false);
        lists.add(roomsSection);
        lists.add(usersSection);

        // --- pied : utilisateur connecté + déconnexion ---
        JLabel who = new JLabel(client.getUsername());
        who.setFont(Theme.font(Font.BOLD, 14));
        who.setForeground(Theme.TEXT);
        JLabel state = new JLabel("Connecté");
        state.setFont(Theme.font(Font.PLAIN, 12));
        state.setForeground(Theme.PRIMARY_SOFT);
        JPanel names = new JPanel();
        names.setOpaque(false);
        names.setLayout(new BoxLayout(names, BoxLayout.Y_AXIS));
        names.add(who);
        names.add(state);
        RoundedButton logoutBtn = new RoundedButton("Déconnexion", RoundedButton.Style.GHOST);
        logoutBtn.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        logoutBtn.addActionListener(e -> logout());
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(Theme.CARD);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(12, 20, 12, 16)));
        footer.add(names, BorderLayout.WEST);
        footer.add(logoutBtn, BorderLayout.EAST);

        sidebar.add(head, BorderLayout.NORTH);
        sidebar.add(lists, BorderLayout.CENTER);
        sidebar.add(footer, BorderLayout.SOUTH);
        return sidebar;
    }

    private static JPanel sidebarSection(String title, JComponent action, JComponent content) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Theme.CARD);
        JLabel l = new JLabel(title.toUpperCase());
        l.setFont(Theme.font(Font.BOLD, 12));
        l.setForeground(Theme.MUTED);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.setBorder(BorderFactory.createEmptyBorder(12, 20, 8, 14));
        head.add(l, BorderLayout.WEST);
        if (action != null) head.add(action, BorderLayout.EAST);
        p.add(head, BorderLayout.NORTH);
        p.add(content, BorderLayout.CENTER);
        return p;
    }

    // =====================================================================
    //  Centre : discussion (salon ou message privé)
    // =====================================================================
    private JPanel buildCenter() {
        // --- en-tête ---
        titleLabel.setFont(Theme.font(Font.BOLD, 20));
        titleLabel.setForeground(Theme.TEXT);
        subtitleLabel.setFont(Theme.font(Font.PLAIN, 13));
        subtitleLabel.setForeground(Theme.MUTED);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(titleLabel);
        titles.add(subtitleLabel);
        leaveBtn.setVisible(false);
        leaveBtn.addActionListener(e -> leaveRoom());
        JPanel header = Theme.headerPanel();
        header.add(titles, BorderLayout.WEST);
        header.add(leaveBtn, BorderLayout.EAST);

        // --- messages du salon / écran d'accueil ---
        roomChatScroll = new JScrollPane(chatView);
        Theme.styleScroll(roomChatScroll);
        roomChatScroll.getViewport().setBackground(Theme.CARD);
        roomChatScroll.getVerticalScrollBar().setUnitIncrement(24);

        JLabel hello = new JLabel("Choisissez un salon");
        hello.setFont(Theme.font(Font.BOLD, 20));
        hello.setForeground(Theme.TEXT);
        hello.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel hint = Theme.muted("Cliquez sur un salon, ou sur un utilisateur pour lui écrire en privé.");
        hint.setAlignmentX(Component.CENTER_ALIGNMENT);
        JPanel helloBox = new JPanel();
        helloBox.setOpaque(false);
        helloBox.setLayout(new BoxLayout(helloBox, BoxLayout.Y_AXIS));
        helloBox.add(hello);
        helloBox.add(Box.createVerticalStrut(6));
        helloBox.add(hint);
        JPanel empty = new JPanel(new GridBagLayout());
        empty.setBackground(Theme.CARD);
        empty.add(helloBox);

        stack.add(empty, "empty");
        stack.add(roomChatScroll, "room");
        cards.show(stack, "empty");

        // --- zone de saisie ---
        RoundedButton sendBtn = new RoundedButton("Envoyer", RoundedButton.Style.PRIMARY);
        JPanel inputBar = new JPanel(new BorderLayout(10, 0));
        inputBar.setBackground(Theme.CARD);
        inputBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        inputBar.add(inputField, BorderLayout.CENTER);
        inputBar.add(sendBtn, BorderLayout.EAST);
        sendBtn.addActionListener(e -> sendMessage());
        inputField.addActionListener(e -> sendMessage());

        JPanel center = new JPanel(new BorderLayout());
        center.add(header, BorderLayout.NORTH);
        center.add(stack, BorderLayout.CENTER);
        center.add(inputBar, BorderLayout.SOUTH);
        return center;
    }

    // =====================================================================
    //  Colonne de droite : membres du salon
    // =====================================================================
    private JPanel buildMembersPanel() {
        disableSelection(membersList);
        membersList.setFixedCellHeight(44);
        membersList.setFocusable(false);
        membersList.setBackground(Theme.CARD);
        membersList.setCellRenderer(new MemberRenderer(client.getUsername()));
        membersList.setToolTipText("Cliquez pour écrire en privé");
        membersList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                String u = itemAt(membersList, e);
                if (u != null && !u.equals(client.getUsername())) openPm(u);
            }
        });
        JLabel title = new JLabel("Dans ce salon");
        title.setFont(Theme.font(Font.BOLD, 14));
        title.setForeground(Theme.PRIMARY_SOFT);
        title.setBorder(BorderFactory.createEmptyBorder(22, 20, 10, 18));
        JScrollPane scroll = new JScrollPane(membersList);
        Theme.styleScroll(scroll);
        scroll.getViewport().setBackground(Theme.CARD);

        JPanel side = new JPanel(new BorderLayout());
        side.setBackground(Theme.CARD);
        side.setPreferredSize(new Dimension(240, 0));
        side.setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, Theme.BORDER));
        side.add(title, BorderLayout.NORTH);
        side.add(scroll, BorderLayout.CENTER);
        return side;
    }

    // =====================================================================
    //  Affichage : salon / conversation privée
    // =====================================================================
    /** Vue (bulles) de la conversation privée avec cet utilisateur ; créée au besoin. */
    private ChatView pmView(String other) {
        String k = key(other);
        ChatView v = pmViews.get(k);
        if (v == null) {
            v = new ChatView();
            v.addSystem("Conversation privée avec " + other);
            JScrollPane sp = new JScrollPane(v);
            Theme.styleScroll(sp);
            sp.getViewport().setBackground(Theme.CARD);
            sp.getVerticalScrollBar().setUnitIncrement(24);
            pmViews.put(k, v);
            pmScrolls.put(k, sp);
            stack.add(sp, "pm:" + k);
            stack.revalidate();
        }
        return v;
    }

    /** Affiche la conversation privée avec cet utilisateur dans le panneau central. */
    private void openPm(String other) {
        pmView(other);
        currentPm = other;
        unread.remove(key(other));
        refreshView();
        SwingUtilities.invokeLater(inputField::requestFocusInWindow);
    }

    /** Revient à l'affichage du salon rejoint. */
    private void showRoomView() {
        currentPm = null;
        refreshView();
        SwingUtilities.invokeLater(inputField::requestFocusInWindow);
    }

    /** Met à jour la carte affichée, l'en-tête et les listes selon l'état courant. */
    private void refreshView() {
        JScrollPane toScroll = null;
        if (currentPm != null) {
            String k = key(currentPm);
            cards.show(stack, "pm:" + k);
            toScroll = pmScrolls.get(k);
        } else if (currentRoom != null) {
            cards.show(stack, "room");
            toScroll = roomChatScroll;
        } else {
            cards.show(stack, "empty");
        }
        refreshHeader();
        roomList.repaint();
        contactsList.repaint();
        if (toScroll != null) scrollDown(toScroll);
    }

    private void refreshHeader() {
        if (currentPm != null) {
            titleLabel.setText(currentPm);
            subtitleLabel.setText("Conversation privée · " + (isOnline(currentPm) ? "en ligne" : "hors ligne"));
            leaveBtn.setVisible(false);
        } else if (currentRoom != null) {
            int n = membersModel.size();
            titleLabel.setText("# " + currentRoom);
            subtitleLabel.setText(n + (n > 1 ? " personnes en ligne" : " personne en ligne"));
            leaveBtn.setVisible(true);
        } else {
            titleLabel.setText("Chat Room");
            subtitleLabel.setText("Choisissez un salon pour commencer");
            leaveBtn.setVisible(false);
        }
    }

    private boolean isOnline(String name) {
        for (int i = 0; i < contactsModel.size(); i++) {
            Contact c = contactsModel.get(i);
            if (c.name().equalsIgnoreCase(name)) return c.online();
        }
        return false;
    }

    private int unreadOf(String name) {
        return unread.getOrDefault(key(name), 0);
    }

    /** Descend en bas de la discussion une fois la carte affichée. */
    private static void scrollDown(JScrollPane sp) {
        SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> {
            JScrollBar sb = sp.getVerticalScrollBar();
            sb.setValue(sb.getMaximum());
        }));
    }

    // =====================================================================
    //  Actions
    // =====================================================================
    private static boolean isPmCommand(String lower) {
        return lower.equals("/pm") || lower.startsWith("/pm ") || lower.equals("/w") || lower.startsWith("/w ");
    }

    private void sendMessage() {
        String text = inputField.getText().trim();
        if (text.isEmpty()) return;

        if (currentPm != null) {                       // on écrit dans une conversation privée
            client.send("PM|" + currentPm + "|" + text);
            inputField.setText("");
            return;
        }
        if (currentRoom == null) {
            JOptionPane.showMessageDialog(this, "Rejoignez d'abord un salon, ou choisissez un utilisateur.");
            return;
        }
        if (isPmCommand(text.toLowerCase())) {
            // /pm nom message  (le message apparaît dans la conversation privée)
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

    private void createRoom() {
        String name = JOptionPane.showInputDialog(this, "Nom du nouveau salon :");
        if (name != null && !name.isBlank()) {
            client.send("CREATE|" + name.trim());
        }
    }

    private void enterRoom(String room) {
        currentRoom = room;
        currentPm = null;
        chatView.clear();
        membersModel.clear();
        refreshView();
        SwingUtilities.invokeLater(inputField::requestFocusInWindow);
    }

    private void leaveRoom() {
        client.send("LEAVE");
        currentRoom = null;
        currentPm = null;
        chatView.clear();
        membersModel.clear();
        refreshView();
    }

    private void logout() {
        client.send("LOGOUT");
        client.close();
        dispose();
        new LoginFrame().setVisible(true);
    }

    private void quitApplication() {
        client.send("LOGOUT");
        client.close();
        dispose();
        System.exit(0);
    }

    private void updateContacts(String data) {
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
        contactsModel.clear();
        for (Contact c : list) contactsModel.addElement(c);
        if (currentPm != null) refreshHeader();        // met à jour "en ligne / hors ligne"
    }

    // =====================================================================
    //  Messages du serveur
    // =====================================================================
    private void onServerMessage(String line) {
        int bar = line.indexOf('|');
        String cmd = bar < 0 ? line : line.substring(0, bar);
        String arg = bar < 0 ? "" : line.substring(bar + 1);

        switch (cmd) {
            case "ROOMS" -> {
                roomsModel.clear();
                if (!arg.isEmpty()) {
                    for (String r : arg.split(",")) roomsModel.addElement(r);
                }
            }
            case "CONTACTS" -> updateContacts(arg);
            case "JOINED" -> enterRoom(arg);
            case "MSG" -> {                                    // MSG|salon|auteur|HH:mm|texte
                String[] p = line.split("\\|", 5);
                if (p.length == 5 && p[1].equals(currentRoom)) {
                    chatView.addMessage(p[2], p[3], p[4], p[2].equals(client.getUsername()));
                }
            }
            case "SYS" -> {                                    // SYS|salon|texte
                String[] p = line.split("\\|", 3);
                if (p.length == 3 && p[1].equals(currentRoom)) chatView.addSystem(p[2]);
            }
            case "USERS" -> {                                  // USERS|salon|a,b,c
                String[] p = line.split("\\|", 3);
                if (p.length == 3 && p[1].equals(currentRoom)) {
                    membersModel.clear();
                    for (String u : p[2].split(",")) if (!u.isEmpty()) membersModel.addElement(u);
                    refreshHeader();
                }
            }
            case "ROOM_FAIL" ->
                    JOptionPane.showMessageDialog(this, arg, "Erreur", JOptionPane.WARNING_MESSAGE);
            case "ERROR" -> {
                if (currentPm != null) pmView(currentPm).addSystem(arg);
                else if (currentRoom != null) chatView.addSystem(arg);
                else JOptionPane.showMessageDialog(this, arg, "Erreur", JOptionPane.WARNING_MESSAGE);
            }
            case "DISCONNECTED" -> {
                JOptionPane.showMessageDialog(this, "Connexion au serveur perdue.", "Erreur", JOptionPane.ERROR_MESSAGE);
                client.close();
                dispose();
                new LoginFrame().setVisible(true);
            }
            default -> { }
        }
    }

    /** Messages privés : PMSG|de|a|HH:mm|texte   et   PMSTATUS|nom|offline. */
    private void onPmLine(String line) {
        if (line.startsWith("PMSTATUS|")) {
            String[] p = line.split("\\|", 3);
            if (p.length == 3 && p[2].equals("offline")) {
                pmView(p[1]).addSystem(p[1] + " est hors ligne : il recevra le message à sa prochaine connexion.");
            }
            return;
        }
        String[] p = line.split("\\|", 5);
        if (p.length != 5) return;
        boolean mine = p[1].equals(client.getUsername());
        String other = mine ? p[2] : p[1];

        pmView(other).addMessage(p[1], p[3], p[4], mine);

        if (!mine && !other.equalsIgnoreCase(currentPm)) {      // conversation pas ouverte : pastille "non lu"
            unread.merge(key(other), 1, Integer::sum);
            contactsList.repaint();
            Toolkit.getDefaultToolkit().beep();
        }
    }

    // =====================================================================
    //  Utilitaires listes
    // =====================================================================
    /** Pas de sélection bleue Swing : on dessine nous-mêmes l'état (salon / conversation ouverts). */
    private static void disableSelection(JList<?> list) {
        list.setSelectionModel(new DefaultListSelectionModel() {
            @Override public void setSelectionInterval(int a, int b) { }
            @Override public void addSelectionInterval(int a, int b) { }
        });
    }

    /** Élément sous la souris (null si le clic est dans le vide sous la liste). */
    private static <T> T itemAt(JList<T> list, MouseEvent e) {
        int i = list.locationToIndex(e.getPoint());
        if (i < 0) return null;
        Rectangle r = list.getCellBounds(i, i);
        return r != null && r.contains(e.getPoint()) ? list.getModel().getElementAt(i) : null;
    }

    // =====================================================================
    //  Rendu des listes
    // =====================================================================
    /** Une ligne par salon : pastille "#" colorée + nom. Le salon affiché est surligné en bordeaux clair. */
    private class RoomRenderer extends JPanel implements ListCellRenderer<String> {
        private String name = "";
        private boolean active;

        RoomRenderer() { setOpaque(false); }

        @Override
        public Component getListCellRendererComponent(JList<? extends String> list, String value,
                                                      int index, boolean isSelected, boolean cellHasFocus) {
            name = value;
            active = currentPm == null && value.equals(currentRoom);
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();

            if (active) {
                g2.setColor(Theme.PRIMARY_LIGHT);
                g2.fillRoundRect(8, 2, w - 16, h - 4, 10, 10);
            }

            int d = 30, cy = (h - d) / 2;
            g2.setColor(Theme.avatarColor(name));
            g2.fillOval(18, cy, d, d);
            g2.setColor(Color.WHITE);
            g2.setFont(Theme.font(Font.BOLD, 15));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString("#", 18 + (d - fm.stringWidth("#")) / 2, cy + (d - fm.getHeight()) / 2 + fm.getAscent());

            g2.setColor(active ? Theme.PRIMARY : Theme.TEXT);
            g2.setFont(Theme.font(Font.BOLD, 14));
            fm = g2.getFontMetrics();
            g2.drawString(name, 60, (h - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    /** Une ligne par utilisateur : avatar + pastille d'état + nom + "hors ligne" ou pastille de messages non lus. */
    private class ContactRenderer extends JPanel implements ListCellRenderer<Contact> {
        private Contact contact = new Contact("", false);
        private boolean active;

        ContactRenderer() { setOpaque(false); }

        @Override
        public Component getListCellRendererComponent(JList<? extends Contact> list, Contact value,
                                                      int index, boolean isSelected, boolean cellHasFocus) {
            contact = value;
            active = value.name().equalsIgnoreCase(currentPm);
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            Color bg = active ? Theme.PRIMARY_LIGHT : Theme.CARD;

            if (active) {
                g2.setColor(bg);
                g2.fillRoundRect(8, 2, w - 16, h - 4, 10, 10);
            }

            String name = contact.name();
            int d = 30, cy = (h - d) / 2;
            Theme.drawAvatar(g2, name, 18, cy, d);

            g2.setColor(contact.online() ? Theme.ONLINE : Theme.OFFLINE);   // pastille d'état
            g2.fillOval(18 + d - 9, cy + d - 9, 10, 10);
            g2.setColor(bg);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawOval(18 + d - 9, cy + d - 9, 10, 10);

            g2.setColor(active ? Theme.PRIMARY : (contact.online() ? Theme.TEXT : Theme.MUTED));
            g2.setFont(Theme.font(Font.BOLD, 14));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(name, 60, (h - fm.getHeight()) / 2 + fm.getAscent());

            int n = unreadOf(name);
            if (n > 0) {                                                     // messages non lus
                String s = n > 9 ? "9+" : String.valueOf(n);
                int bd = 22, bx = w - 18 - bd, by = (h - bd) / 2;
                g2.setColor(Theme.PRIMARY);
                g2.fillOval(bx, by, bd, bd);
                g2.setColor(Color.WHITE);
                g2.setFont(Theme.font(Font.BOLD, 11));
                fm = g2.getFontMetrics();
                g2.drawString(s, bx + (bd - fm.stringWidth(s)) / 2, by + (bd - fm.getHeight()) / 2 + fm.getAscent());
            } else {
                String state = contact.online() ? "en ligne" : "hors ligne";
                g2.setFont(Theme.font(Font.PLAIN, 12));
                g2.setColor(contact.online() ? Theme.PRIMARY_SOFT : Theme.MUTED);
                fm = g2.getFontMetrics();
                g2.drawString(state, w - 18 - fm.stringWidth(state), (h - fm.getHeight()) / 2 + fm.getAscent());
            }
            g2.dispose();
        }
    }

    /** Membre du salon : avatar coloré + pastille verte + nom. */
    private static class MemberRenderer extends JPanel implements ListCellRenderer<String> {
        private final String me;
        private String name = "";

        MemberRenderer(String me) {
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
            int h = getHeight(), d = 28, cy = (h - d) / 2;
            Theme.drawAvatar(g2, name, 20, cy, d);
            g2.setColor(Theme.ONLINE);
            g2.fillOval(20 + d - 9, cy + d - 9, 10, 10);
            g2.setColor(Theme.CARD);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawOval(20 + d - 9, cy + d - 9, 10, 10);
            boolean isMe = name.equals(me);
            g2.setFont(Theme.font(isMe ? Font.BOLD : Font.PLAIN, 14));
            g2.setColor(Theme.TEXT);
            FontMetrics fm = g2.getFontMetrics();
            String text = isMe ? name + " (vous)" : name;
            g2.drawString(text, 58, (h - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }
}