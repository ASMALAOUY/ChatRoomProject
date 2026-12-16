package app;

import view.LoginFrame;
import view.Theme;

import javax.swing.*;

/** Point d'entrée du CLIENT (lancez autant d'instances que vous voulez). */
public class Main {
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) { }
        Theme.apply();
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}