package view;

import javax.swing.*;
import java.awt.*;

/** Mise en page commune Login / Inscription : bannière à gauche, formulaire à droite. */
public class AuthPanel extends JPanel {

    public AuthPanel(String subtitle, JComponent form) {
        setLayout(new BorderLayout());

        GradientPanel banner = new GradientPanel(Theme.PRIMARY, Theme.ACCENT, true);
        banner.setLayout(new GridBagLayout());
        banner.setPreferredSize(new Dimension(310, 0));

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));

        JLabel logo = new JLabel("Chat Room");
        logo.setFont(Theme.font(Font.BOLD, 34));
        logo.setForeground(Color.WHITE);
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel sub = new JLabel("<html><body style='width:210px'>" + subtitle + "</body></html>");
        sub.setFont(Theme.font(Font.PLAIN, 15));
        sub.setForeground(new Color(255, 255, 255, 220));
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);

        text.add(logo);
        text.add(Box.createVerticalStrut(12));
        text.add(sub);
        banner.add(text);

        JPanel right = new JPanel(new GridBagLayout());
        right.setBackground(Theme.CARD);
        right.add(form);

        add(banner, BorderLayout.WEST);
        add(right, BorderLayout.CENTER);
    }
}