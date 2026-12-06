package com.linkup.model;

public class Acknowledgment {

    private String messageId;
    private boolean success;
    private MessageStatus status;
    private String description;
    private long timestamp;

    // Default constructor
    public Acknowledgment() {
    }

    // Parameterized constructor
    public Acknowledgment(String messageId,
                          boolean success,
                          MessageStatus status,
                          String description,
                          long timestamp) {

        this.messageId = messageId;
        this.success = success;
        this.status = status;
        this.description = description;
        this.timestamp = timestamp;
    }

    // Getters and setters

    public String getMessageId() {
        return messageId;
    }

    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public MessageStatus getStatus() {
        return status;
    }

    public void setStatus(MessageStatus status) {
        this.status = status;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
}