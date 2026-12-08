package com.linkup.repository;

import com.linkup.model.Message;
import com.linkup.model.MessageStatus;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Read-only queries that return only the messages a user is allowed to see.
 * User IDs are stored as text in the messages table, so they are passed as strings.
 * Every query is limited to messages the given user sent or received.
 */
@Repository
public class ConversationRepository {

    private final JdbcTemplate jdbcTemplate;

    public ConversationRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<Message> rowMapper = (rs, rowNum) ->
            new Message(
                    rs.getString("message_id"),
                    rs.getString("sender_id"),
                    rs.getString("receiver_id"),
                    rs.getString("content"),
                    rs.getLong("timestamp"),
                    MessageStatus.valueOf(rs.getString("status"))
            );

    /** Messages exchanged between two users, in both directions, oldest first. */
    public List<Message> findBetween(String userA, String userB) {
        String sql = """
                SELECT * FROM messages
                WHERE (sender_id = ? AND receiver_id = ?)
                   OR (sender_id = ? AND receiver_id = ?)
                ORDER BY timestamp ASC, message_id ASC
                """;
        return jdbcTemplate.query(sql, rowMapper, userA, userB, userB, userA);
    }

    /** Every message the user sent or received, oldest first. */
    public List<Message> findForUser(String userId) {
        String sql = """
                SELECT * FROM messages
                WHERE sender_id = ? OR receiver_id = ?
                ORDER BY timestamp ASC, message_id ASC
                """;
        return jdbcTemplate.query(sql, rowMapper, userId, userId);
    }
}
