package view;

import javax.swing.*;
import java.awt.*;

/** Champ mot de passe arrondi avec placeholder. */
public class RoundedPasswordField extends JPasswordField {
    private final String placeholder;

    public RoundedPasswordField(String placeholder) {
        this.placeholder = placeholder;
        setColumns(22);
        Theme.styleField(this);
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        d.height = 42;
        return d;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Theme.paintFieldBackground(g, this);
        super.paintComponent(g);
        Theme.paintPlaceholder(g, this, placeholder);
    }
}