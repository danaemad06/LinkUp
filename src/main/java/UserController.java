package com.linkup.controller;

import com.linkup.model.User;
import com.linkup.repository.UserRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Lists users so a logged-in user can pick someone to chat with.
 * Only public fields (id and username) are returned. Password hashes are never exposed.
 */
@RestController
@RequestMapping("/api")
public class UserController {

    private final UserRepository userRepository;

    public UserController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/users")
    public ResponseEntity<?> listUsers(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute(AuthController.SESSION_USER_ID) == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("type", "error", "message", "Not logged in"));
        }

        List<Map<String, Object>> users = userRepository.findAll().stream()
                .map(this::toPublicView)
                .toList();
        return ResponseEntity.ok(users);
    }

    // Only id and username leave the server
    private Map<String, Object> toPublicView(User user) {
        return Map.of("id", user.getId(), "username", user.getUsername());
    }
}