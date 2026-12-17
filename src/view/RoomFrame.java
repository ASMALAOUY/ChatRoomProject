package view;

import client.ChatClient;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/** Liste des salons : rejoindre, créer, se déconnecter. */
public class RoomFrame extends JFrame {

    private final ChatClient client;
    private final DefaultListModel<String> model = new DefaultListModel<>();
    private final JList<String> roomList = new JList<>(model);

    public RoomFrame(ChatClient client) {
        super("Chat Room - Salons");
        this.client = client;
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

        // ----- liste -----
        roomList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        roomList.setBackground(Theme.BG);
        roomList.setFixedCellHeight(60);
        roomList.setCellRenderer(new RoomRenderer());
        JScrollPane scroll = new JScrollPane(roomList);
        Theme.styleScroll(scroll);
        scroll.getViewport().setBackground(Theme.BG);
        JPanel center = new JPanel(new BorderLayout());
        center.setBackground(Theme.BG);
        center.setBorder(BorderFactory.createEmptyBorder(16, 20, 8, 20));
        center.add(scroll, BorderLayout.CENTER);

        // ----- boutons -----
        RoundedButton joinBtn = new RoundedButton("Rejoindre", RoundedButton.Style.PRIMARY);
        RoundedButton createBtn = new RoundedButton("Créer un salon", RoundedButton.Style.SECONDARY);
        RoundedButton logoutBtn = new RoundedButton("Déconnexion", RoundedButton.Style.DANGER);
        JPanel bar = new JPanel(new GridLayout(1, 3, 10, 0));
        bar.setBackground(Theme.BG);
        bar.setBorder(BorderFactory.createEmptyBorder(8, 20, 20, 20));
        bar.add(joinBtn);
        bar.add(createBtn);
        bar.add(logoutBtn);

        JPanel root = new JPanel(new BorderLayout());
        root.add(header, BorderLayout.NORTH);
        root.add(center, BorderLayout.CENTER);
        root.add(bar, BorderLayout.SOUTH);
        setContentPane(root);

        joinBtn.addActionListener(e -> joinSelected());
        createBtn.addActionListener(e -> createRoom());
        logoutBtn.addActionListener(e -> logout());
        roomList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) joinSelected();
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { logout(); }
        });

        client.setListener(this::onServerMessage);
        client.send("ROOMS");

        setSize(460, 560);
        setMinimumSize(new Dimension(420, 480));
        setLocationRelativeTo(null);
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
}