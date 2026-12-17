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

    // Palette noir & roug
    public static final Color BG            = new Color(0x0D0D10);   // fond général
    public static final Color CARD          = new Color(0x17171C);   // panneaux
    public static final Color SURFACE       = new Color(0x202027);   // champs, bulles reçues
    public static final Color PRIMARY       = new Color(0xE11D2E);   // rouge principal
    public static final Color PRIMARY_DARK  = new Color(0xB4121F);   // rouge survol
    public static final Color PRIMARY_LIGHT = new Color(0x2B1417);   // fond rouge très sombre
    public static final Color PRIMARY_SOFT  = new Color(0xFF6B76);   // rouge clair (textes)
    public static final Color ACCENT        = new Color(0x0A0A0A);   // noir (fin du dégradé)
    public static final Color TEXT          = new Color(0xF5F5F7);
    public static final Color MUTED         = new Color(0x9A9AA5);
    public static final Color BORDER        = new Color(0x2F2F38);
    public static final Color DANGER        = new Color(0x7F1D1D);
    public static final Color DANGER_DARK   = new Color(0x991B1B);
    public static final Color ONLINE        = new Color(0x22C55E);

    private static final String FAMILY = "Segoe UI";

    private Theme() { }

    public static Font font(int style, int size) {
        return new Font(FAMILY, style, size);
    }

    /** A appeler une fois au démarrage (polices par défaut des boîtes de dialogue, etc.). */
    public static void apply() {
        FontUIResource base = new FontUIResource(font(Font.PLAIN, 14));
        UIManager.put("OptionPane.background", CARD);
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

    /** Barres de défilement fines et sombres. */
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
        g2.setColor(SURFACE);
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
        g2.setColor(new Color(0x6B6B76));
        g2.setFont(c.getFont());
        FontMetrics fm = g2.getFontMetrics();
        int y = (c.getHeight() - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(placeholder, c.getInsets().left, y);
        g2.dispose();
    }
}