package server;

import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/** Liste des utilisateurs connectés (thread-safe). */
public class ClientManager {
    private final Map<String, ClientHandler> clients = new ConcurrentHashMap<>();

    /** Retourne false si cet utilisateur est déjà connecté. */
    public boolean tryAdd(String username, ClientHandler handler) {
        return clients.putIfAbsent(username, handler) == null;
    }

    public void remove(String username, ClientHandler handler) {
        clients.remove(username, handler);
    }

    /** Cherche un utilisateur connecté (sans tenir compte des majuscules), ou null. */
    public ClientHandler find(String username) {
        for (Map.Entry<String, ClientHandler> e : clients.entrySet()) {
            if (e.getKey().equalsIgnoreCase(username)) return e.getValue();
        }
        return null;
    }

    /** Message protocole : ONLINE|a,b,c  (tous les utilisateurs connectés). */
    public String onlineMessage() {
        return "ONLINE|" + String.join(",", new TreeSet<>(clients.keySet()));
    }

    public void broadcastAll(String message) {
        for (ClientHandler h : clients.values()) {
            h.send(message);
        }
    }

    public int count() { return clients.size(); }
}