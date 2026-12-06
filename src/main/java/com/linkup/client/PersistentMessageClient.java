package com.linkup.client;

import com.linkup.model.SendRequest;
import com.linkup.model.Acknowledgment;
import com.linkup.model.MessageStatus;
import com.linkup.model.FailedMessage;

import java.util.List;
import java.util.Objects;

public class PersistentMessageClient {

    private final String userId;

    private final ReliableMessageClient reliableClient;

    private final OutgoingMessageRepository repository;

    private final FailedMessageRepository failedRepository;

    public PersistentMessageClient(
            String serverUrl, String userId) {

        ClientDatabase database =
                new ClientDatabase(userId);

        this.userId = userId;

        this.reliableClient =
                new ReliableMessageClient(serverUrl);

        this.repository =
                new OutgoingMessageRepository(database);

        this.failedRepository =
                new FailedMessageRepository(database);
    }

    // Create a new outgoing message

    public SendRequest createMessage(
            String receiverId, String content) {

        return reliableClient.createMessage(
                userId,
                receiverId,
                content
        );
    }

    // Save before attempting transmission

    public synchronized Acknowledgment sendMessage(
            SendRequest message)
            throws InterruptedException {

        validateMessage(message);

        boolean previouslyFailed =
                failedRepository.findAll()
                .stream()
                .anyMatch(m -> m.getMessageId().equals(
                        message.getMessageId()
                ));

        if (previouslyFailed) {

            throw new IllegalArgumentException(
                    "Message was permanently rejected. "
                    + "Create a corrected message with a new ID."
            );
        }

        boolean saved = repository.saveMessage(message);

        if (saved) {

            System.out.println(
                    "Message saved in outgoing queue: "
                    + message.getMessageId()
            );

        } else {

            SendRequest existing = repository.findAll()
                    .stream()
                    .filter(m -> m.getMessageId().equals(
                            message.getMessageId()))
                    .findFirst()
                    .orElseThrow(() ->
                            new IllegalStateException(
                                    "Queued message not found"
                            ));

            if (!sameMessage(existing, message)) {

                throw new IllegalArgumentException(
                        "Outgoing message ID conflict"
                );
            }

            System.out.println(
                    "Message already exists in outgoing queue: "
                    + message.getMessageId()
            );
        }

        return transmitMessage(message);
    }

    // Attempt transmission of a queued message

    private Acknowledgment transmitMessage(
            SendRequest message)
            throws InterruptedException {

        Acknowledgment acknowledgment =
                reliableClient.sendWithRetry(message);

        // Successful server acceptance

        if (isValidAcknowledgment(
                message, acknowledgment)) {

            repository.deleteMessage(
                    message.getMessageId()
            );

            System.out.println(
                    "Message removed from outgoing queue: "
                    + message.getMessageId()
            );

        // Permanent rejection

        } else if (isPermanentRejection(
                message, acknowledgment)) {

            failedRepository.moveToFailed(
                    message,
                    acknowledgment.getDescription()
            );

            System.out.println(
                    "Message permanently rejected: "
                    + message.getMessageId()
            );

            System.out.println(
                    "Reason: "
                    + acknowledgment.getDescription()
            );

        // Temporary failure

        } else {

            System.out.println(
                    "Message retained in outgoing queue: "
                    + message.getMessageId()
            );
        }

        return acknowledgment;
    }

    // Retry all pending outgoing messages

    public synchronized void retryPendingMessages()
            throws InterruptedException {

        List<SendRequest> pendingMessages =
                repository.findAll();

        System.out.println("==============================");
        System.out.println("OUTGOING QUEUE RECOVERY");
        System.out.println("==============================");

        System.out.println(
                "Pending messages: "
                + pendingMessages.size()
        );

        int successful = 0;

        int failed = 0;

        int permanentlyRejected = 0;

        for (SendRequest message : pendingMessages) {

            validateMessage(message);

            Acknowledgment acknowledgment =
                    transmitMessage(message);

            if (isValidAcknowledgment(
                    message, acknowledgment)) {

                successful++;

            } else if (isPermanentRejection(
                    message, acknowledgment)) {

                permanentlyRejected++;

            } else {

                failed++;
            }
        }

        System.out.println(
                "Successfully recovered: " + successful
        );

        System.out.println(
                "Unsuccessful transmissions: " + failed
        );

        System.out.println(
                "Permanently rejected: "
                + permanentlyRejected
        );

        System.out.println(
                "Remaining pending messages: "
                + repository.countMessages()
        );

        System.out.println(
                "Total failed messages: "
                + failedRepository.countMessages()
        );
    }

    // Identify permanent rejection

    private boolean isPermanentRejection(
            SendRequest message,
            Acknowledgment acknowledgment) {

        if (acknowledgment == null
                || acknowledgment.isSuccess()
                || !message.getMessageId().equals(
                        acknowledgment.getMessageId())
                || acknowledgment.getDescription() == null) {

            return false;
        }

        String reason = acknowledgment.getDescription();

        return reason.equals("PERMANENT_REJECTION:400")
                || reason.equals("PERMANENT_REJECTION:409");
    }

    // Validate successful acknowledgment

    private boolean isValidAcknowledgment(
            SendRequest message,
            Acknowledgment acknowledgment) {

        return acknowledgment != null
                && acknowledgment.isSuccess()
                && message.getMessageId().equals(
                        acknowledgment.getMessageId()
                )
                && (
                    acknowledgment.getStatus()
                        == MessageStatus.SENT
                    ||
                    acknowledgment.getStatus()
                        == MessageStatus.DELIVERED
                    ||
                    acknowledgment.getStatus()
                        == MessageStatus.READ
                );
    }

    // Validate outgoing message data

    private void validateMessage(SendRequest message) {

        if (message == null) {

            throw new IllegalArgumentException(
                    "Message cannot be null"
            );
        }

        if (!userId.equals(message.getSenderId())) {

            throw new IllegalArgumentException(
                    "Invalid sender ID"
            );
        }

        if (message.getMessageId() == null
                || message.getMessageId().isBlank()
                || message.getMessageId().length() > 100) {

            throw new IllegalArgumentException(
                    "Invalid message ID"
            );
        }

        if (message.getReceiverId() == null
                || message.getReceiverId().isBlank()
                || message.getReceiverId().length() > 100) {

            throw new IllegalArgumentException(
                    "Invalid receiver ID"
            );
        }

        if (message.getContent() == null
                || message.getContent().isBlank()
                || message.getContent().length() > 5000) {

            throw new IllegalArgumentException(
                    "Invalid message content"
            );
        }

        if (message.getTimestamp() <= 0) {

            throw new IllegalArgumentException(
                    "Invalid timestamp"
            );
        }
    }

    // Compare messages with identical IDs

    private boolean sameMessage(
            SendRequest first, SendRequest second) {

        return Objects.equals(
                    first.getMessageId(),
                    second.getMessageId()
                )
                && Objects.equals(
                    first.getSenderId(),
                    second.getSenderId()
                )
                && Objects.equals(
                    first.getReceiverId(),
                    second.getReceiverId()
                )
                && Objects.equals(
                    first.getContent(),
                    second.getContent()
                )
                && first.getTimestamp()
                    == second.getTimestamp();
    }

    // Retrieve pending messages

    public List<SendRequest> getPendingMessages() {

        return repository.findAll();
    }

    // Count pending messages

    public int getPendingMessageCount() {

        return repository.countMessages();
    }

    // Retrieve permanently rejected messages

    public List<FailedMessage> getFailedMessages() {

        return failedRepository.findAll();
    }

    // Count permanently rejected messages

    public int getFailedMessageCount() {

        return failedRepository.countMessages();
    }
}