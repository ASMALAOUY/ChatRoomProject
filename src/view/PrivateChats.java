package view;

import client.ChatClient;

import java.awt.Toolkit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Gère les fenêtres de messages privés (une par interlocuteur) et leur historique en mémoire. */
public final class PrivateChats {

    private static PrivateChats current;

    private final ChatClient client;
    private final Map<String, PrivateChatFrame> frames = new HashMap<>();
    private final Map<String, List<String[]>> history = new HashMap<>();

    private PrivateChats(ChatClient client) {
        this.client = client;
    }

    /** Installe le gestionnaire pour ce client (une seule fois par connexion). */
    public static void ensureInstalled(ChatClient client) {
        if (current != null && current.client == client) return;
        if (current != null) current.closeAll();
        PrivateChats pc = new PrivateChats(client);
        current = pc;
        client.setPmListener(pc::onPmLine);
        client.setCloseHook(pc::closeAll);
    }

    /** Ouvre (ou met au premier plan) la discussion privée avec cet utilisateur. */
    public static void open(String other) {
        if (current == null) return;
        PrivateChatFrame f = current.frameFor(other);
        f.setVisible(true);
        f.toFront();
    }

    private static String key(String name) { return name.toLowerCase(); }

    private PrivateChatFrame frameFor(String other) {
        String k = key(other);
        PrivateChatFrame f = frames.get(k);
        if (f == null) {
            f = new PrivateChatFrame(client, other, this);
            for (String[] h : history.getOrDefault(k, new ArrayList<>())) {
                f.addMessage(h[0], h[1], h[2], Boolean.parseBoolean(h[3]));
            }
            frames.put(k, f);
        }
        return f;
    }

    /** Reçoit PMSG|... ou PMSTATUS|nom|offline (dans le thread Swing). */
    private void onPmLine(String line) {
        if (line.startsWith("PMSTATUS|")) {
            String[] p = line.split("\\|", 3);
            if (p.length == 3 && p[2].equals("offline")) {
                PrivateChatFrame f = frameFor(p[1]);
                f.addSystem(p[1] + " est hors ligne : il recevra le message à sa prochaine connexion.");
                if (!f.isVisible()) f.setVisible(true);
            }
            return;
        }
        onPmsg(line);
    }

    /** Appelé quand le serveur envoie PMSG|de|a|HH:mm|texte (dans le thread Swing). */
    private void onPmsg(String line) {
        String[] p = line.split("\\|", 5);
        if (p.length != 5) return;
        boolean mine = p[1].equals(client.getUsername());
        String other = mine ? p[2] : p[1];

        PrivateChatFrame f = frameFor(other);
        history.computeIfAbsent(key(other), k -> new ArrayList<>())
               .add(new String[]{p[1], p[3], p[4], String.valueOf(mine)});
        f.addMessage(p[1], p[3], p[4], mine);

        if (!f.isVisible()) f.setVisible(true);
        if (!mine && !f.isActive()) Toolkit.getDefaultToolkit().beep();
    }

    void frameClosed(String other) {
        frames.remove(key(other));
    }

    void closeAll() {
        List<PrivateChatFrame> copy = new ArrayList<>(frames.values());
        frames.clear();
        history.clear();
        for (PrivateChatFrame f : copy) f.dispose();
        if (current == this) current = null;
    }
}