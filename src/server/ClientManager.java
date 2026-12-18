package server;

import dao.UserDAO;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Liste des utilisateurs connectés (thread-safe). */
public class ClientManager {
    private final Map<String, ClientHandler> clients = new ConcurrentHashMap<>();
    private final UserDAO userDAO = new UserDAO();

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

    /** Message protocole : CONTACTS|nom:1,nom:0  (tous les comptes ; 1 = en ligne, 0 = hors ligne). */
    public String contactsMessage() {
        List<String> all = userDAO.findAllUsernames();
        StringBuilder sb = new StringBuilder("CONTACTS|");
        boolean first = true;
        for (String u : all) {
            if (!first) sb.append(',');
            first = false;
            sb.append(u).append(':').append(find(u) != null ? 1 : 0);
        }
        return sb.toString();
    }

    public void broadcastAll(String message) {
        for (ClientHandler h : clients.values()) {
            h.send(message);
        }
    }

    public int count() { return clients.size(); }
}