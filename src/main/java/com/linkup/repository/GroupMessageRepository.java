package com.linkup.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Database access for group_messages.
 * Each message gets a server ID (id) that only grows, so clients can ask for
 * "everything after ID N". UNIQUE(sender_id, client_message_id) prevents duplicates.
 */
@Repository
public class GroupMessageRepository {

    /** A stored group message, as returned to clients. */
    public record GroupMessage(long id, long groupId, long senderId,
                               String clientMessageId, String content, long createdAt) {
    }

    private final JdbcTemplate jdbcTemplate;

    public GroupMessageRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<GroupMessage> rowMapper = (rs, rowNum) ->
            new GroupMessage(
                    rs.getLong("id"),
                    rs.getLong("group_id"),
                    rs.getLong("sender_id"),
                    rs.getString("client_message_id"),
                    rs.getString("content"),
                    rs.getLong("created_at")
            );

    /** Inserts the message unless the sender already used this client ID. Returns true if inserted. */
    public boolean insertIfAbsent(long groupId, long senderId, String clientMessageId, String content) {
        String sql = """
                INSERT INTO group_messages (group_id, sender_id, client_message_id, content, created_at)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT(sender_id, client_message_id) DO NOTHING
                """;
        int rows = jdbcTemplate.update(sql, groupId, senderId, clientMessageId, content,
                System.currentTimeMillis());
        return rows > 0;
    }

    /** Finds a message by its sender and client-generated ID, or null. */
    public GroupMessage findBySenderAndClientId(long senderId, String clientMessageId) {
        List<GroupMessage> results = jdbcTemplate.query(
                "SELECT * FROM group_messages WHERE sender_id = ? AND client_message_id = ?",
                rowMapper, senderId, clientMessageId);
        return results.isEmpty() ? null : results.get(0);
    }

    /** Messages of a group with server ID greater than afterId, oldest first. */
    public List<GroupMessage> findAfter(long groupId, long afterId, int limit) {
        return jdbcTemplate.query(
                "SELECT * FROM group_messages WHERE group_id = ? AND id > ? ORDER BY id ASC LIMIT ?",
                rowMapper, groupId, afterId, limit);
    }
}
