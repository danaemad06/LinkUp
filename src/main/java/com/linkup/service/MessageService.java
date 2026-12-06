package com.linkup.service;

import com.linkup.model.DeliveryRequest;
import com.linkup.model.Message;
import com.linkup.model.SendRequest;
import com.linkup.model.MessageStatus;
import com.linkup.model.Acknowledgment;
import com.linkup.repository.MessageRepository;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MessageService {

    private final MessageRepository messageRepository;

    // Constructor
    public MessageService(MessageRepository messageRepository) {
        this.messageRepository = messageRepository;
    }

    // Send a new message
    public Acknowledgment sendMessage(SendRequest request) {

        Message message = new Message(
                request.getMessageId(),
                request.getSenderId(),
                request.getReceiverId(),
                request.getContent(),
                request.getTimestamp(),
                MessageStatus.SENT
        );

        // Attempt to save the message permanently
        boolean saved = messageRepository.saveMessage(message);

        // Check for duplicate messages
        if (!saved) {

            Message existing = messageRepository.findById(
                    request.getMessageId()
            );

            if (existing == null) {
                throw new IllegalStateException(
                        "Existing message could not be retrieved"
                );
            }

            boolean sameMessage =
                    existing.getSenderId().equals(request.getSenderId())
                    && existing.getReceiverId().equals(request.getReceiverId())
                    && existing.getContent().equals(request.getContent())
                    && existing.getTimestamp() == request.getTimestamp();

            // Reject conflicting message IDs
            if (!sameMessage) {

                return new Acknowledgment(
                        request.getMessageId(),
                        false,
                        null,
                        "Message ID conflict",
                        System.currentTimeMillis()
                );
            }

            // Acknowledge an identical repeated message
            return new Acknowledgment(
                    existing.getMessageId(),
                    true,
                    existing.getStatus(),
                    "Message already accepted",
                    System.currentTimeMillis()
            );
        }

        // Acknowledge successful database storage
        return new Acknowledgment(
                message.getMessageId(),
                true,
                MessageStatus.SENT,
                "Message stored successfully in SQLite",
                System.currentTimeMillis()
        );
    }

    // Retrieve a specific message
    public Message getMessage(String messageId) {

        return messageRepository.findById(messageId);
    }

    // Retrieve all messages
    public List<Message> getAllMessages() {

        return messageRepository.findAll();
    }
 // Process recipient delivery acknowledgment
    public Acknowledgment acknowledgeDelivery(
            DeliveryRequest request) {

        Message message = messageRepository.findById(
                request.getMessageId()
        );

        // Check whether the message exists
        if (message == null) {
            return new Acknowledgment(
                    request.getMessageId(),
                    false,
                    null,
                    "Message not found",
                    System.currentTimeMillis()
            );
        }

        // Check whether the receiver matches
        if (!message.getReceiverId().equals(
                request.getReceiverId())) {

            return new Acknowledgment(
                    request.getMessageId(),
                    false,
                    null,
                    "Invalid receiver",
                    System.currentTimeMillis()
            );
        }

        // Update the message status
        boolean updated = messageRepository.markDelivered(
                request.getMessageId(),
                request.getReceiverId()
        );

        // Retrieve the current database status
        Message current = messageRepository.findById(
                request.getMessageId()
        );

        if (current != null &&
                (current.getStatus() == MessageStatus.DELIVERED
                || current.getStatus() == MessageStatus.READ)) {

            return new Acknowledgment(
                    request.getMessageId(),
                    true,
                    current.getStatus(),
                    updated
                        ? "Message delivered successfully"
                        : "Delivery already acknowledged",
                    System.currentTimeMillis()
            );
        }

        return new Acknowledgment(
                request.getMessageId(),
                false,
                null,
                "Unable to update delivery status",
                System.currentTimeMillis()
        );
    }
 // Retrieve undelivered messages for offline synchronization
    public List<Message> synchronizeMessages(String receiverId) {

        return messageRepository.findUndeliveredMessages(
                receiverId
        );
    }
}