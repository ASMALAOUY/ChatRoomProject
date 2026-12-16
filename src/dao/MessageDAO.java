package dao;

import database.DatabaseConnection;
import model.Message;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MessageDAO {

    public boolean save(Message m) {
        String sql = "INSERT INTO messages(user_id, room_id, content) "
                   + "SELECT u.id, r.id, ? FROM users u, rooms r WHERE u.username = ? AND r.name = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, m.getContent());
            ps.setString(2, m.getSender());
            ps.setString(3, m.getRoom());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Derniers messages d'un salon, du plus ancien au plus récent. */
    public List<Message> getHistory(String roomName, int limit) {
        List<Message> list = new ArrayList<>();
        String sql = "SELECT u.username, m.content, m.sent_at FROM messages m "
                   + "JOIN users u ON u.id = m.user_id JOIN rooms r ON r.id = m.room_id "
                   + "WHERE r.name = ? ORDER BY m.id DESC LIMIT ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, roomName);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Message(rs.getString("username"), roomName,
                            rs.getString("content"), rs.getTimestamp("sent_at").toLocalDateTime()));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        Collections.reverse(list);
        return list;
    }
}