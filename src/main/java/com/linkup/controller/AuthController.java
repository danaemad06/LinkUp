package com.linkup.controller;

import com.linkup.service.AuthService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Account endpoints: registration (login, logout and /me are added later).
 */
@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** JSON body for registration: {"username": "...", "password": "..."} */
    public record RegisterRequest(String username, String password) {
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody RegisterRequest request) {
        try {
            long id = authService.register(request.username(), request.password());
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(Map.of("id", id, "username", request.username()));
        } catch (IllegalArgumentException e) {
            // Invalid username or password format
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("type", "error", "message", e.getMessage()));
        } catch (IllegalStateException e) {
            // Username already taken
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("type", "error", "message", e.getMessage()));
        }
    }
}
