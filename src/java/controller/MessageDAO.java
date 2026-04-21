package controller;

import controller.Message;
import java.sql.*;
import java.util.*;

public class MessageDAO {
    private String jdbcURL     = "jdbc:mysql://localhost:3306/scms"; // update DB name if needed
    private String jdbcUsername = "root";
    private String jdbcPassword = "password";

    protected Connection getConnection() throws SQLException, ClassNotFoundException {
        Class.forName("com.mysql.cj.jdbc.Driver");
        return DriverManager.getConnection(jdbcURL, jdbcUsername, jdbcPassword);
    }

    /**
     * Save a new private message between two users.
     */
    public boolean saveMessage(int senderId, int recipientId, String messageText) {
        String sql = "INSERT INTO private_messages (sender_id, recipient_id, message_text) VALUES (?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, senderId);
            ps.setInt(2, recipientId);
            ps.setString(3, messageText);
            return ps.executeUpdate() > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Returns the list of unique people the current user has chatted with,
     * plus the last message and its timestamp.
     * Expected columns in `users`: id, full_name, email
     */
    public List<Map<String, Object>> getConversations(int userId) {
        List<Map<String, Object>> conversations = new ArrayList<>();
        String sql =
            "SELECT u.id AS otherUserId, u.full_name AS fullName, u.email, " +
            "       pm.message_text AS lastMessage, pm.sent_at AS lastMessageAt " +
            "FROM users u " +
            "JOIN private_messages pm ON pm.id = ( " +
            "    SELECT MAX(pm2.id) FROM private_messages pm2 " +
            "    WHERE (pm2.sender_id = ? AND pm2.recipient_id = u.id) " +
            "       OR (pm2.sender_id = u.id AND pm2.recipient_id = ?) " +
            ") " +
            "WHERE u.id != ? " +
            "  AND EXISTS ( " +
            "      SELECT 1 FROM private_messages pm3 " +
            "      WHERE (pm3.sender_id = ? AND pm3.recipient_id = u.id) " +
            "         OR (pm3.sender_id = u.id AND pm3.recipient_id = ?) " +
            ") " +
            "ORDER BY pm.sent_at DESC";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, userId);
            ps.setInt(3, userId);
            ps.setInt(4, userId);
            ps.setInt(5, userId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Map<String, Object> conv = new LinkedHashMap<>();
                conv.put("otherUserId", rs.getInt("otherUserId"));
                conv.put("fullName",    rs.getString("fullName"));
                conv.put("email",       rs.getString("email"));
                conv.put("lastMessage", rs.getString("lastMessage"));
                conv.put("lastMessageAt", rs.getString("lastMessageAt"));
                conversations.add(conv);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return conversations;
    }

    /**
     * Returns all messages exchanged between userId and otherUserId,
     * ordered oldest-first.
     */
    public List<Message> getChatHistory(int userId, int otherUserId) {
        List<Message> messages = new ArrayList<>();
        String sql =
            "SELECT id, sender_id, recipient_id, message_text, sent_at " +
            "FROM private_messages " +
            "WHERE (sender_id = ? AND recipient_id = ?) " +
            "   OR (sender_id = ? AND recipient_id = ?) " +
            "ORDER BY sent_at ASC LIMIT 200";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, otherUserId);
            ps.setInt(3, otherUserId);
            ps.setInt(4, userId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Message msg = new Message();
                msg.setId(rs.getInt("id"));
                msg.setSenderId(rs.getInt("sender_id"));
                msg.setRecipientId(rs.getInt("recipient_id"));
                msg.setMessageText(rs.getString("message_text"));
                msg.setSentAt(rs.getString("sent_at"));
                messages.add(msg);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return messages;
    }

    /**
     * Look up a user by email address.
     * Returns a map with keys: id, fullName, email — or null if not found.
     */
    public Map<String, Object> getUserByEmail(String email) {
        String sql = "SELECT id, full_name, email FROM users WHERE email = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                Map<String, Object> user = new LinkedHashMap<>();
                user.put("id",       rs.getInt("id"));
                user.put("fullName", rs.getString("full_name"));
                user.put("email",    rs.getString("email"));
                return user;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }
}