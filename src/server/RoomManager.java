package server;

import dao.RoomDAO;
import model.Room;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

public class RoomManager {
    private final Map<String, Set<ClientHandler>> rooms = new ConcurrentHashMap<>();
    private final RoomDAO roomDAO = new RoomDAO();

    public RoomManager() {
        for (Room r : roomDAO.findAll()) {
            rooms.put(r.getName(), ConcurrentHashMap.newKeySet());
        }
    }

    public boolean exists(String name) { return rooms.containsKey(name); }

    public synchronized boolean createRoom(String name) {
        if (rooms.containsKey(name) || !roomDAO.create(name)) {
            return false;
        }
        rooms.put(name, ConcurrentHashMap.newKeySet());
        return true;
    }

    public String roomsMessage() {
        return "ROOMS|" + String.join(",", new TreeSet<>(rooms.keySet()));
    }

    public void join(String room, ClientHandler h) {
        Set<ClientHandler> set = rooms.get(room);
        if (set != null) set.add(h);
    }

    public void leave(String room, ClientHandler h) {
        Set<ClientHandler> set = rooms.get(room);
        if (set != null) set.remove(h);
    }

    public void broadcast(String room, String message) {
        Set<ClientHandler> set = rooms.get(room);
        if (set == null) return;
        for (ClientHandler h : set) {
            h.send(message);
        }
    }

    public void broadcastUsers(String room) {
        Set<ClientHandler> set = rooms.get(room);
        if (set == null) return;
        Set<String> names = new TreeSet<>();
        for (ClientHandler h : set) names.add(h.getUsername());
        broadcast(room, "USERS|" + room + "|" + String.join(",", names));
    }
}