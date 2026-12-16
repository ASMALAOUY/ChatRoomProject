package view;

import javax.swing.*;
import java.awt.*;

/** Panneau à fond dégradé (bannière), avec cercles décoratifs optionnels. */
public class GradientPanel extends JPanel {
    private final Color c1;
    private final Color c2;
    private final boolean decorated;

    public GradientPanel(Color c1, Color c2, boolean decorated) {
        this.c1 = c1;
        this.c2 = c2;
        this.decorated = decorated;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setPaint(new GradientPaint(0, 0, c1, getWidth(), getHeight(), c2));
        g2.fillRect(0, 0, getWidth(), getHeight());
        if (decorated) {
            g2.setColor(new Color(255, 255, 255, 28));
            g2.fillOval(getWidth() - 120, -60, 220, 220);
            g2.setColor(new Color(255, 255, 255, 18));
            g2.fillOval(-70, getHeight() - 90, 200, 200);
        }
        g2.dispose();
    }
}