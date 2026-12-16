package server;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ClientManager {
    private final Map<String, ClientHandler> clients = new ConcurrentHashMap<>();

    /** Retourne false si cet utilisateur est déjà connecté. */
    public boolean tryAdd(String username, ClientHandler handler) {
        return clients.putIfAbsent(username, handler) == null;
    }

    public void remove(String username, ClientHandler handler) {
        clients.remove(username, handler);
    }

    public void broadcastAll(String message) {
        for (ClientHandler h : clients.values()) {
            h.send(message);
        }
    }

    public int count() { return clients.size(); }
}