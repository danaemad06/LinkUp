package com.linkup.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

/**
 * Database access for chat_groups and group_members.
 * All queries use parameters (?) so user input can never change the SQL.
 *
 * Note: the connection pool has a single connection, so a query must be finished
 * before another one starts. Member lists are therefore loaded after the group rows.
 */
@Repository
public class GroupRepository {

    /** A group with its member IDs, as returned to clients. */
    public record GroupInfo(long id, String name, long ownerId, List<Long> memberIds) {
    }

    /** A group row without its members, used while loading. */
    private record GroupRow(long id, String name, long ownerId) {
    }

    private final JdbcTemplate jdbcTemplate;

    public GroupRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Inserts a group row and returns its generated ID. */
    public long insertGroup(String name, long ownerId) {
        String sql = "INSERT INTO chat_groups (name, owner_id, created_at) VALUES (?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, name);
            ps.setLong(2, ownerId);
            ps.setLong(3, System.currentTimeMillis());
            return ps;
        }, keyHolder);

        return keyHolder.getKey().longValue();
    }

    /** Adds one user to a group. Ignored if the user is already a member. */
    public void addMember(long groupId, long userId) {
        jdbcTemplate.update(
                "INSERT OR IGNORE INTO group_members (group_id, user_id) VALUES (?, ?)",
                groupId, userId);
    }

    /** True if the user belongs to the group. Used before sending or reading group messages. */
    public boolean isMember(long groupId, long userId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM group_members WHERE group_id = ? AND user_id = ?",
                Integer.class, groupId, userId);
        return count != null && count > 0;
    }

    /** Returns the member IDs of a group in a stable order. */
    public List<Long> findMemberIds(long groupId) {
        return jdbcTemplate.queryForList(
                "SELECT user_id FROM group_members WHERE group_id = ? ORDER BY user_id ASC",
                Long.class, groupId);
    }

    /** Returns the groups a user belongs to. */
    public List<GroupInfo> findGroupsForUser(long userId) {
        String sql = """
                SELECT g.id, g.name, g.owner_id
                FROM chat_groups g
                JOIN group_members m ON m.group_id = g.id
                WHERE m.user_id = ?
                ORDER BY g.id ASC
                """;
        // Step 1: load the group rows completely (this releases the connection)
        List<GroupRow> rows = jdbcTemplate.query(sql,
                (rs, rowNum) -> new GroupRow(rs.getLong("id"), rs.getString("name"), rs.getLong("owner_id")),
                userId);

        // Step 2: load the members of each group
        return rows.stream()
                .map(r -> new GroupInfo(r.id(), r.name(), r.ownerId(), findMemberIds(r.id())))
                .toList();
    }

    /** Returns one group, or null if it does not exist. */
    public GroupInfo findById(long groupId) {
        List<GroupRow> rows = jdbcTemplate.query(
                "SELECT id, name, owner_id FROM chat_groups WHERE id = ?",
                (rs, rowNum) -> new GroupRow(rs.getLong("id"), rs.getString("name"), rs.getLong("owner_id")),
                groupId);
        if (rows.isEmpty()) {
            return null;
        }
        GroupRow row = rows.get(0);
        return new GroupInfo(row.id(), row.name(), row.ownerId(), findMemberIds(row.id()));
    }
}
