package com.linkup.model;

/**
 * A registered LinkUp user. The password is stored only as a BCrypt hash.
 */
public class User {

    private long id;
    private String username;
    private String passwordHash;
    private long createdAt;

    public User() {
    }

    public User(long id, String username, String passwordHash, long createdAt) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.createdAt = createdAt;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
}
