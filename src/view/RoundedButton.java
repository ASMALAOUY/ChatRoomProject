package view;

import javax.swing.*;
import java.awt.*;

/** Bouton arrondi avec effet de survol. */
public class RoundedButton extends JButton {

    public enum Style { PRIMARY, SECONDARY, DANGER, GHOST }

    private final Style style;

    public RoundedButton(String text, Style style) {
        super(text);
        this.style = style;
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setFont(Theme.font(Font.BOLD, 14));
        setBorder(BorderFactory.createEmptyBorder(11, 22, 11, 22));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        boolean hover = getModel().isRollover() || getModel().isPressed();
        Color bg, fg, border = null;
        if (!isEnabled()) {
            bg = new Color(0x2A2A32);
            fg = new Color(0x6B6B76);
        } else if (style == Style.PRIMARY) {
            bg = hover ? Theme.PRIMARY_DARK : Theme.PRIMARY;
            fg = Color.WHITE;
        } else if (style == Style.DANGER) {
            bg = hover ? Theme.DANGER_DARK : Theme.DANGER;
            fg = Color.WHITE;
        } else if (style == Style.SECONDARY) {
            bg = hover ? Theme.PRIMARY_LIGHT : Theme.CARD;
            fg = Theme.PRIMARY_SOFT;
            border = Theme.PRIMARY;
        } else { // GHOST : pour les fonds colorés
            bg = new Color(255, 255, 255, hover ? 80 : 40);
            fg = Color.WHITE;
            border = new Color(255, 255, 255, 120);
        }

        g2.setColor(bg);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
        if (border != null) {
            g2.setColor(border);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 12, 12);
        }

        g2.setFont(getFont());
        g2.setColor(fg);
        FontMetrics fm = g2.getFontMetrics();
        int x = (getWidth() - fm.stringWidth(getText())) / 2;
        int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(getText(), x, y);
        g2.dispose();
    }
}