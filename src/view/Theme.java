package view;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.FontUIResource;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;

/** Couleurs, polices et petits utilitaires partagés par toutes les fenêtres. */
public final class Theme {

    // Palette claire et professionnelle (blanc, gris doux, bordeaux)
    public static final Color BG            = new Color(0xF6F4F5);   // fond général
    public static final Color CARD          = Color.WHITE;           // panneaux
    public static final Color SURFACE       = new Color(0xF1EDEF);   // cartes d'action, survol, pastilles
    public static final Color FIELD         = new Color(0xF8F6F7);   // fond des champs de saisie
    public static final Color PRIMARY       = new Color(0x7A1F3D);   // bordeaux principal
    public static final Color PRIMARY_DARK  = new Color(0x611630);   // bordeaux survol
    public static final Color PRIMARY_LIGHT = new Color(0xF8E9EE);   // fond bordeaux très clair
    public static final Color PRIMARY_SOFT  = new Color(0x7A1F3D);   // bordeaux des textes
    public static final Color ACCENT        = new Color(0x4A0E22);   // bordeaux foncé (fin du dégradé)
    public static final Color TEXT          = new Color(0x1F2933);
    public static final Color MUTED         = new Color(0x8A94A3);
    public static final Color BORDER        = new Color(0xE6E1E4);
    public static final Color DANGER        = new Color(0xE5484D);
    public static final Color DANGER_DARK   = new Color(0xCC373C);
    public static final Color ONLINE        = new Color(0x22C55E);   // reste vert : indique « en ligne »
    public static final Color OFFLINE       = new Color(0xC5CBD5);

    private static final Color[] AVATARS = {
        new Color(0x7A1F3D), new Color(0x3B82F6), new Color(0xF59E0B), new Color(0x8B5CF6),
        new Color(0xEC4899), new Color(0x14B8A6), new Color(0xEF4444), new Color(0x6366F1)
    };

    private static final String FAMILY = "Segoe UI";

    private Theme() { }

    public static Font font(int style, int size) {
        return new Font(FAMILY, style, size);
    }

    /** A appeler une fois au démarrage (polices par défaut des boîtes de dialogue, etc.). */
    public static void apply() {
        FontUIResource base = new FontUIResource(font(Font.PLAIN, 14));
        UIManager.put("OptionPane.background", CARD);
        UIManager.put("Panel.foreground", TEXT);
        UIManager.put("Panel.background", CARD);
        UIManager.put("OptionPane.messageForeground", TEXT);
        for (String key : new String[]{"Label.font", "Button.font", "TextField.font", "PasswordField.font",
                "List.font", "OptionPane.messageFont", "OptionPane.buttonFont", "TextArea.font"}) {
            UIManager.put(key, base);
        }
    }

    // ---------- fabriques de composants ----------
    public static JLabel title(String text) {
        JLabel l = new JLabel(text);
        l.setFont(font(Font.BOLD, 26));
        l.setForeground(TEXT);
        return l;
    }

    public static JLabel muted(String text) {
        JLabel l = new JLabel(text);
        l.setFont(font(Font.PLAIN, 13));
        l.setForeground(MUTED);
        return l;
    }

    public static JLabel fieldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(font(Font.BOLD, 12));
        l.setForeground(TEXT);
        return l;
    }

    public static JPanel formPanel() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(CARD);
        p.setBorder(new EmptyBorder(32, 36, 32, 36));
        return p;
    }

    /** Aligne à gauche et étire en largeur dans un BoxLayout vertical. */
    public static <T extends JComponent> T row(T c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        return c;
    }

    /** Barres de défilement fines et discrètes. */
    public static void styleScroll(JScrollPane sp) {
        sp.setBorder(null);
        sp.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(10, 0));
        sp.getHorizontalScrollBar().setUI(new ModernScrollBarUI());
        sp.getHorizontalScrollBar().setPreferredSize(new Dimension(0, 10));
    }

    // ---------- dessin commun des champs de saisie ----------
    static void styleField(JTextComponent c) {
        c.setOpaque(false);
        c.setBorder(new EmptyBorder(8, 14, 8, 14));
        c.setFont(font(Font.PLAIN, 14));
        c.setForeground(TEXT);
        c.setCaretColor(PRIMARY);
        c.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { c.repaint(); }
            @Override public void focusLost(FocusEvent e) { c.repaint(); }
        });
    }

    static void paintFieldBackground(Graphics g, JTextComponent c) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(FIELD);
        g2.fillRoundRect(0, 0, c.getWidth() - 1, c.getHeight() - 1, 12, 12);
        g2.setColor(c.hasFocus() ? PRIMARY : BORDER);
        g2.setStroke(new BasicStroke(c.hasFocus() ? 2f : 1f));
        g2.drawRoundRect(1, 1, c.getWidth() - 3, c.getHeight() - 3, 12, 12);
        g2.dispose();
    }

    static void paintPlaceholder(Graphics g, JTextComponent c, String placeholder) {
        if (placeholder == null || placeholder.isEmpty() || !c.getText().isEmpty()) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setColor(new Color(0xA3ABB8));
        g2.setFont(c.getFont());
        FontMetrics fm = g2.getFontMetrics();
        int y = (c.getHeight() - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(placeholder, c.getInsets().left, y);
        g2.dispose();
    }

    // ---------- avatars ----------
    public static Color avatarColor(String name) {
        int h = name == null ? 0 : name.toLowerCase().hashCode();
        return AVATARS[Math.floorMod(h, AVATARS.length)];
    }

    /** Pastille ronde colorée avec l'initiale du nom. */
    public static void drawAvatar(Graphics2D g2, String name, int x, int y, int d) {
        g2.setColor(avatarColor(name));
        g2.fillOval(x, y, d, d);
        g2.setColor(Color.WHITE);
        g2.setFont(font(Font.BOLD, Math.max(11, d / 2 - 1)));
        FontMetrics fm = g2.getFontMetrics();
        String ini = (name == null || name.isEmpty()) ? "?" : name.substring(0, 1).toUpperCase();
        g2.drawString(ini, x + (d - fm.stringWidth(ini)) / 2, y + (d - fm.getHeight()) / 2 + fm.getAscent());
    }

    /** En-tête blanc avec fine ligne de séparation (remplace l'ancien bandeau dégradé). */
    public static JPanel headerPanel() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(CARD);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER),
                new EmptyBorder(14, 22, 14, 22)));
        return p;
    }
}