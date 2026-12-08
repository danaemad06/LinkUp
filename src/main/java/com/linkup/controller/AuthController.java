package com.linkup.controller;

import com.linkup.model.User;
import com.linkup.repository.UserRepository;
import com.linkup.service.AuthService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Account endpoints: register, login, logout and current user.
 * The logged-in user's ID is kept in the HTTP session under SESSION_USER_ID.
 */
@RestController
@RequestMapping("/api")
public class AuthController {

    /** Session attribute holding the authenticated user's ID. Other components read this. */
    public static final String SESSION_USER_ID = "userId";

    private final AuthService authService;
    private final UserRepository userRepository;

    public AuthController(AuthService authService, UserRepository userRepository) {
        this.authService = authService;
        this.userRepository = userRepository;
    }

    /** JSON body for register and login: {"username": "...", "password": "..."} */
    public record Credentials(String username, String password) {
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody Credentials request) {
        try {
            long id = authService.register(request.username(), request.password());
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(Map.of("id", id, "username", request.username()));
        } catch (IllegalArgumentException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (IllegalStateException e) {
            return error(HttpStatus.CONFLICT, e.getMessage());
        }
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Credentials request,
                                                     HttpServletRequest httpRequest) {
        User user = authService.authenticate(request.username(), request.password());
        if (user == null) {
            // Same message for unknown user and wrong password, so usernames cannot be probed
            return error(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }

        // Discard any old session and create a new one (prevents session fixation)
        HttpSession old = httpRequest.getSession(false);
        if (old != null) {
            old.invalidate();
        }
        HttpSession session = httpRequest.getSession(true);
        session.setAttribute(SESSION_USER_ID, user.getId());

        return ResponseEntity.ok(Map.of("id", user.getId(), "username", user.getUsername()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, Object>> logout(HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.ok(Map.of("message", "Logged out"));
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> me(HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(false);
        if (session == null || session.getAttribute(SESSION_USER_ID) == null) {
            return error(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        long userId = (Long) session.getAttribute(SESSION_USER_ID);
        User user = userRepository.findById(userId);
        if (user == null) {
            session.invalidate();
            return error(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        return ResponseEntity.ok(Map.of("id", user.getId(), "username", user.getUsername()));
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("type", "error", "message", message));
    }
}