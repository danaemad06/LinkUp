package com.linkup.controller;

import com.linkup.service.GroupMessageService;
import com.linkup.service.GroupMessageService.NotMemberException;
import com.linkup.service.GroupMessageService.SendResult;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Group message endpoints. The sender is always the logged-in user.
 *   POST /api/groups/{groupId}/messages
 *   GET  /api/groups/{groupId}/messages?after=0
 */
@RestController
@RequestMapping("/api/groups/{groupId}/messages")
public class GroupMessageController {

    private final GroupMessageService service;

    public GroupMessageController(GroupMessageService service) {
        this.service = service;
    }

    /** Body: {"clientMessageId": "uuid", "content": "hello"} */
    public record SendGroupMessageRequest(String clientMessageId, String content) {
    }

    @PostMapping
    public ResponseEntity<?> send(@PathVariable long groupId,
                                  @RequestBody SendGroupMessageRequest body,
                                  HttpServletRequest request) {
        Long me = currentUserId(request);
        if (me == null) {
            return error(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        try {
            SendResult result = service.send(me, groupId, body.clientMessageId(), body.content());
            // 201 for a new message, 200 when a retry returned the existing one
            HttpStatus status = result.duplicate() ? HttpStatus.OK : HttpStatus.CREATED;
            return ResponseEntity.status(status).body(result.message());
        } catch (NotMemberException e) {
            return error(HttpStatus.FORBIDDEN, e.getMessage());
        } catch (IllegalArgumentException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (IllegalStateException e) {
            return error(HttpStatus.CONFLICT, e.getMessage());
        }
    }

    @GetMapping
    public ResponseEntity<?> history(@PathVariable long groupId,
                                     @RequestParam(name = "after", defaultValue = "0") long after,
                                     @RequestParam(name = "limit", defaultValue = "100") int limit,
                                     HttpServletRequest request) {
        Long me = currentUserId(request);
        if (me == null) {
            return error(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        try {
            return ResponseEntity.ok(service.history(me, groupId, after, limit));
        } catch (NotMemberException e) {
            return error(HttpStatus.FORBIDDEN, e.getMessage());
        }
    }

    private Long currentUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        return (Long) session.getAttribute(AuthController.SESSION_USER_ID);
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("type", "error", "message", message));
    }
}
