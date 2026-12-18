package dao;

import database.DatabaseConnection;
import model.PrivateMessage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class PrivateMessageDAO {

    /** Enregistre un message privé (delivered = false si le destinataire est hors ligne). */
    public boolean save(String sender, String receiver, String content, boolean delivered) {
        String sql = "INSERT INTO private_messages(sender_id, receiver_id, content, delivered) "
                   + "SELECT s.id, r.id, ?, ? FROM users s, users r WHERE s.username = ? AND r.username = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, content);
            ps.setBoolean(2, delivered);
            ps.setString(3, sender);
            ps.setString(4, receiver);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Messages reçus pendant que l'utilisateur était hors ligne, du plus ancien au plus récent. */
    public List<PrivateMessage> fetchUndelivered(String receiver) {
        List<PrivateMessage> list = new ArrayList<>();
        String sql = "SELECT pm.id, s.username AS sender, pm.content, pm.sent_at "
                   + "FROM private_messages pm "
                   + "JOIN users s ON s.id = pm.sender_id "
                   + "JOIN users r ON r.id = pm.receiver_id "
                   + "WHERE r.username = ? AND pm.delivered = 0 ORDER BY pm.id";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, receiver);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new PrivateMessage(rs.getInt("id"), rs.getString("sender"), receiver,
                            rs.getString("content"), rs.getTimestamp("sent_at").toLocalDateTime()));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    public void markDelivered(List<Integer> ids) {
        if (ids.isEmpty()) return;
        String sql = "UPDATE private_messages SET delivered = 1 WHERE id = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            for (int id : ids) {
                ps.setInt(1, id);
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}