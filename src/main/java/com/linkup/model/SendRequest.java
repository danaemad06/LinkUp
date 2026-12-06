package com.linkup.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;

public class SendRequest {

    @NotBlank(message = "Message ID is required")
    @Size(max = 100, message = "Message ID is too long")
    private String messageId;

    @NotBlank(message = "Sender ID is required")
    @Size(max = 100, message = "Sender ID is too long")
    private String senderId;

    @NotBlank(message = "Receiver ID is required")
    @Size(max = 100, message = "Receiver ID is too long")
    private String receiverId;

    @NotBlank(message = "Message content cannot be empty")
    @Size(max = 5000, message = "Message exceeds maximum length")
    private String content;

    @Positive(message = "Timestamp must be positive")
    private long timestamp;

    // Default constructor
    public SendRequest() {
    }

    // Parameterized constructor
    public SendRequest(String messageId, String senderId,
                       String receiverId, String content,
                       long timestamp) {

        this.messageId = messageId;
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.content = content;
        this.timestamp = timestamp;
    }

    // Getters and setters

    public String getMessageId() {
        return messageId;
    }

    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }

    public String getSenderId() {
        return senderId;
    }

    public void setSenderId(String senderId) {
        this.senderId = senderId;
    }

    public String getReceiverId() {
        return receiverId;
    }

    public void setReceiverId(String receiverId) {
        this.receiverId = receiverId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
}