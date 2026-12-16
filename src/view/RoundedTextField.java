package view;

import javax.swing.*;
import java.awt.*;

/** Champ texte arrondi avec texte d'indication (placeholder). */
public class RoundedTextField extends JTextField {
    private final String placeholder;

    public RoundedTextField(String placeholder) {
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