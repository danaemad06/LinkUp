package com.linkup.repository;

import com.linkup.model.Message;
import com.linkup.model.MessageStatus;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class MessageRepository {

    private final JdbcTemplate jdbcTemplate;

    public MessageRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Convert database rows into Java Message objects
    private final RowMapper<Message> rowMapper = (rs, rowNum) ->
            new Message(
                    rs.getString("message_id"),
                    rs.getString("sender_id"),
                    rs.getString("receiver_id"),
                    rs.getString("content"),
                    rs.getLong("timestamp"),
                    MessageStatus.valueOf(rs.getString("status"))
            );

    // Save a new message without creating duplicates
    public boolean saveMessage(Message message) {

        String sql = """
                INSERT INTO messages
                (message_id, sender_id, receiver_id,
                 content, timestamp, status)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(message_id) DO NOTHING
                """;

        int rows = jdbcTemplate.update(
                sql,
                message.getMessageId(),
                message.getSenderId(),
                message.getReceiverId(),
                message.getContent(),
                message.getTimestamp(),
                message.getStatus().name()
        );

        return rows > 0;
    }

    // Find a message by its ID
    public Message findById(String messageId) {

        String sql = """
                SELECT * FROM messages
                WHERE message_id = ?
                """;

        List<Message> results =
                jdbcTemplate.query(sql, rowMapper, messageId);

        return results.isEmpty() ? null : results.get(0);
    }

    // Retrieve all stored messages
    public List<Message> findAll() {

        String sql = """
                SELECT * FROM messages
                ORDER BY timestamp ASC, message_id ASC
                """;

        return jdbcTemplate.query(sql, rowMapper);
    }

    // Retrieve undelivered messages for a recipient
    public List<Message> findUndeliveredMessages(
            String receiverId) {

        String sql = """
                SELECT * FROM messages
                WHERE receiver_id = ?
                AND status IN ('PENDING', 'SENT')
                ORDER BY timestamp ASC, message_id ASC
                """;

        return jdbcTemplate.query(
                sql, rowMapper, receiverId
        );
    }

    // Mark a message as delivered
    public boolean markDelivered(
            String messageId, String receiverId) {

        String sql = """
                UPDATE messages
                SET status = 'DELIVERED'
                WHERE message_id = ?
                AND receiver_id = ?
                AND status = 'SENT'
                """;

        int rows = jdbcTemplate.update(
                sql,
                messageId,
                receiverId
        );

        return rows > 0;
    }
}