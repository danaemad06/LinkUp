package com.linkup.controller;

import com.linkup.model.Message;
import com.linkup.model.SendRequest;
import com.linkup.model.DeliveryRequest;
import com.linkup.model.Acknowledgment;
import com.linkup.service.MessageService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/messages")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    // Send a message
    @PostMapping("/send")
    public ResponseEntity<Acknowledgment> sendMessage(
            @Valid @RequestBody SendRequest request) {

        Acknowledgment acknowledgment =
                messageService.sendMessage(request);

        if (!acknowledgment.isSuccess()) {
            return ResponseEntity.status(409)
                    .body(acknowledgment);
        }

        return ResponseEntity.ok(acknowledgment);
    }

    // Retrieve a specific message
    @GetMapping("/{messageId}")
    public ResponseEntity<Message> getMessage(
            @PathVariable String messageId) {

        Message message =
                messageService.getMessage(messageId);

        if (message == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(message);
    }

    // Retrieve all messages
    @GetMapping
    public ResponseEntity<List<Message>> getAllMessages() {

        return ResponseEntity.ok(
                messageService.getAllMessages()
        );
    }

    // Receive delivery acknowledgment
    @PostMapping("/ack")
    public ResponseEntity<Acknowledgment> acknowledgeDelivery(
            @Valid @RequestBody DeliveryRequest request) {

        Acknowledgment acknowledgment =
                messageService.acknowledgeDelivery(request);

        if (acknowledgment.isSuccess()) {
            return ResponseEntity.ok(acknowledgment);
        }

        if ("Message not found".equals(
                acknowledgment.getDescription())) {

            return ResponseEntity.status(404)
                    .body(acknowledgment);
        }

        if ("Invalid receiver".equals(
                acknowledgment.getDescription())) {

            return ResponseEntity.status(403)
                    .body(acknowledgment);
        }

        return ResponseEntity.status(409)
                .body(acknowledgment);
    }
 // Retrieve undelivered messages when a recipient reconnects
    @GetMapping("/sync/{receiverId}")
    public ResponseEntity<List<Message>> synchronizeMessages(
            @PathVariable("receiverId") String receiverId) {

        if (receiverId.isBlank() || receiverId.length() > 100) {
            return ResponseEntity.badRequest().build();
        }

        List<Message> messages =
                messageService.synchronizeMessages(receiverId);

        return ResponseEntity.ok(messages);
    }
}