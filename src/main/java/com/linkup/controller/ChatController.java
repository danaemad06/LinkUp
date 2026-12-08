package com.linkup.controller;

import com.linkup.model.Acknowledgment;
import com.linkup.model.DeliveryRequest;
import com.linkup.model.Message;
import com.linkup.model.SendRequest;
import com.linkup.repository.ConversationRepository;
import com.linkup.repository.UserRepository;
import com.linkup.service.MessageService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Secured message endpoints. The user is always taken from the login session,
 * never from the request body, so nobody can send as or read for someone else.
 * Reuses Member 2's MessageService for storage, duplicates and delivery state.
 */
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final MessageService messageService;
    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;

    public ChatController(MessageService messageService,
                          ConversationRepository conversationRepository,
                          UserRepository userRepository) {
        this.messageService = messageService;
        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
    }

    /** Body for sending: {"clientMessageId": "uuid", "recipientId": 2, "content": "hi"} */
    public record SendChatRequest(String clientMessageId, Long recipientId, String content) {
    }

    /** Body for acknowledging delivery: {"messageId": "uuid"} */
    public record AckChatRequest(String messageId) {
    }

    @PostMapping("/send")
    public ResponseEntity<?> send(@RequestBody SendChatRequest body, HttpServletRequest request) {
        Long me = currentUserId(request);
        if (me == null) {
            return error(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        if (body.clientMessageId() == null || body.clientMessageId().isBlank()
                || body.clientMessageId().length() > 100) {
            return error(HttpStatus.BAD_REQUEST, "clientMessageId is required (max 100 characters)");
        }
        if (body.content() == null || body.content().isBlank() || body.content().length() > 5000) {
            return error(HttpStatus.BAD_REQUEST, "Message content must be 1-5000 characters");
        }
        if (body.recipientId() == null || body.recipientId().equals(me)
                || userRepository.findById(body.recipientId()) == null) {
            return error(HttpStatus.BAD_REQUEST, "Unknown recipient");
        }

        // The sender is the logged-in user, whatever the client claims
        SendRequest toStore = new SendRequest(
                body.clientMessageId(),
                String.valueOf(me),
                String.valueOf(body.recipientId()),
                body.content(),
                System.currentTimeMillis());

        Acknowledgment ack = messageService.sendMessage(toStore);
        return ResponseEntity.status(ack.isSuccess() ? HttpStatus.OK : HttpStatus.CONFLICT).body(ack);
    }

    /** Undelivered messages for the logged-in user (used after reconnecting). */
    @GetMapping("/sync")
    public ResponseEntity<?> sync(HttpServletRequest request) {
        Long me = currentUserId(request);
        if (me == null) {
            return error(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        List<Message> messages = messageService.synchronizeMessages(String.valueOf(me));
        return ResponseEntity.ok(messages);
    }

    /** Only the recipient can confirm delivery. */
    @PostMapping("/ack")
    public ResponseEntity<?> ack(@RequestBody AckChatRequest body, HttpServletRequest request) {
        Long me = currentUserId(request);
        if (me == null) {
            return error(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        if (body.messageId() == null || body.messageId().isBlank()) {
            return error(HttpStatus.BAD_REQUEST, "messageId is required");
        }
        Acknowledgment ack = messageService.acknowledgeDelivery(
                new DeliveryRequest(body.messageId(), String.valueOf(me)));

        if (ack.isSuccess()) {
            return ResponseEntity.ok(ack);
        }
        if ("Message not found".equals(ack.getDescription())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ack);
        }
        if ("Invalid receiver".equals(ack.getDescription())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ack);
        }
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ack);
    }

    /**
     * History for the logged-in user. With ?with=ID it returns only the conversation
     * with that user. Without it, every message the user sent or received.
     */
    @GetMapping("/history")
    public ResponseEntity<?> history(@RequestParam(name = "with", required = false) Long with,
                                     HttpServletRequest request) {
        Long me = currentUserId(request);
        if (me == null) {
            return error(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        List<Message> messages = (with == null)
                ? conversationRepository.findForUser(String.valueOf(me))
                : conversationRepository.findBetween(String.valueOf(me), String.valueOf(with));
        return ResponseEntity.ok(messages);
    }

    // The logged-in user's ID from the session, or null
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
