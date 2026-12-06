package com.linkup.model;

public class FailedMessage {

    private String messageId;

    private String senderId;

    private String receiverId;

    private String content;

    private long timestamp;

    private String failureReason;

    private long failedAt;

    public FailedMessage() {
    }

    public FailedMessage(
            String messageId,
            String senderId,
            String receiverId,
            String content,
            long timestamp,
            String failureReason,
            long failedAt) {

        this.messageId = messageId;
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.content = content;
        this.timestamp = timestamp;
        this.failureReason = failureReason;
        this.failedAt = failedAt;
    }

    public String getMessageId() {
        return messageId;
    }

    public String getSenderId() {
        return senderId;
    }

    public String getReceiverId() {
        return receiverId;
    }

    public String getContent() {
        return content;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public long getFailedAt() {
        return failedAt;
    }
}