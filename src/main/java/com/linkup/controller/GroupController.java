package com.linkup.controller;

import com.linkup.repository.GroupRepository.GroupInfo;
import com.linkup.service.GroupService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Group chat endpoints. Both require a logged-in user.
 */
@RestController
@RequestMapping("/api/groups")
public class GroupController {

    private final GroupService groupService;

    public GroupController(GroupService groupService) {
        this.groupService = groupService;
    }

    /** JSON body: {"name": "Study group", "memberIds": [2, 3]} */
    public record CreateGroupRequest(String name, List<Long> memberIds) {
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody CreateGroupRequest request,
                                    HttpServletRequest httpRequest) {
        Long userId = currentUserId(httpRequest);
        if (userId == null) {
            return unauthorized();
        }
        try {
            GroupInfo group = groupService.createGroup(userId, request.name(), request.memberIds());
            return ResponseEntity.status(HttpStatus.CREATED).body(group);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("type", "error", "message", e.getMessage()));
        }
    }

    @GetMapping
    public ResponseEntity<?> list(HttpServletRequest httpRequest) {
        Long userId = currentUserId(httpRequest);
        if (userId == null) {
            return unauthorized();
        }
        return ResponseEntity.ok(groupService.getGroupsForUser(userId));
    }

    // Reads the logged-in user's ID from the session, or null if not logged in
    private Long currentUserId(HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(false);
        if (session == null) {
            return null;
        }
        return (Long) session.getAttribute(AuthController.SESSION_USER_ID);
    }

    private ResponseEntity<Map<String, Object>> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("type", "error", "message", "Not logged in"));
    }
}
