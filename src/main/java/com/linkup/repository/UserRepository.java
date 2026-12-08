package com.linkup.repository;

import com.linkup.model.User;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

/**
 * Database access for the users table.
 * All queries use parameters (?) so user input can never change the SQL.
 */
@Repository
public class UserRepository {

    private final JdbcTemplate jdbcTemplate;

    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Converts a database row into a User object
    private final RowMapper<User> rowMapper = (rs, rowNum) ->
            new User(
                    rs.getLong("id"),
                    rs.getString("username"),
                    rs.getString("password_hash"),
                    rs.getLong("created_at")
            );

    // Inserts a new user and returns the generated ID
    public long insert(String username, String passwordHash) {
        String sql = "INSERT INTO users (username, password_hash, created_at) VALUES (?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, username);
            ps.setString(2, passwordHash);
            ps.setLong(3, System.currentTimeMillis());
            return ps;
        }, keyHolder);

        return keyHolder.getKey().longValue();
    }

    // Finds a user by username, or returns null if none exists
    public User findByUsername(String username) {
        List<User> results = jdbcTemplate.query(
                "SELECT * FROM users WHERE username = ?", rowMapper, username);
        return results.isEmpty() ? null : results.get(0);
    }

    // Finds a user by ID, or returns null if none exists
    public User findById(long id) {
        List<User> results = jdbcTemplate.query(
                "SELECT * FROM users WHERE id = ?", rowMapper, id);
        return results.isEmpty() ? null : results.get(0);
    }

    // Returns all users (the caller must hide password hashes)
    public List<User> findAll() {
        return jdbcTemplate.query("SELECT * FROM users ORDER BY id ASC", rowMapper);
    }
}
