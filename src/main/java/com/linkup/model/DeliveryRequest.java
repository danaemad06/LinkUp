package com.linkup.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class DeliveryRequest {

    @NotBlank(message = "Message ID is required")
    @Size(max = 100)
    private String messageId;

    @NotBlank(message = "Receiver ID is required")
    @Size(max = 100)
    private String receiverId;

    // Default constructor
    public DeliveryRequest() {
    }

    // Parameterized constructor
    public DeliveryRequest(String messageId, String receiverId) {
        this.messageId = messageId;
        this.receiverId = receiverId;
    }

    // Getters and setters

    public String getMessageId() {
        return messageId;
    }

    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }

    public String getReceiverId() {
        return receiverId;
    }

    public void setReceiverId(String receiverId) {
        this.receiverId = receiverId;
    }
}