package com.linkup.service;

import com.linkup.model.User;
import com.linkup.repository.UserRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Registration and login rules. Passwords are only ever stored as BCrypt hashes.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** Registers a user and returns the new user ID. */
    public long register(String username, String password) {
        if (username == null || !username.matches("[A-Za-z0-9_]{3,30}")) {
            throw new IllegalArgumentException("Username must be 3-30 letters, digits or underscores");
        }
        if (password == null || password.length() < 8 || password.length() > 72) {
            throw new IllegalArgumentException("Password must be 8-72 characters");
        }
        if (userRepository.findByUsername(username) != null) {
            throw new IllegalStateException("Username already taken");
        }
        try {
            return userRepository.insert(username, encoder.encode(password));
        } catch (DataIntegrityViolationException e) {
            throw new IllegalStateException("Username already taken");
        }
    }

    /** Returns the user if the credentials are correct, otherwise null. */
    public User authenticate(String username, String password) {
        if (username == null || password == null) {
            return null;
        }
        User user = userRepository.findByUsername(username);
        if (user == null || !encoder.matches(password, user.getPasswordHash())) {
            return null;
        }
        return user;
    }
}
