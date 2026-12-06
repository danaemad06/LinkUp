package com.linkup.client;

import com.linkup.model.Message;
import java.util.List;

public class ReceivedMessageStore {

    private final ReceivedMessageRepository repository;
    private final String userId;

    public ReceivedMessageStore(String userId) {

        ClientDatabase database =
                new ClientDatabase(userId);

        this.userId = userId;

        this.repository =
                new ReceivedMessageRepository(database);
    }

    // Receive and permanently store a message
    public boolean receiveMessage(Message message) {

        if (!userId.equals(message.getReceiverId())) {

            throw new IllegalArgumentException(
                    "Message belongs to another recipient"
            );
        }

        boolean saved = repository.saveMessage(message);

        if (saved) {

            System.out.println(
                    "New message received: "
                    + message.getMessageId()
            );

            return true;
        }

        System.out.println(
                "Duplicate message ignored: "
                + message.getMessageId()
        );

        return false;
    }

    public boolean containsMessage(String messageId) {

        return repository.containsMessage(messageId);
    }

    public Message getMessage(String messageId) {

        return repository.findById(messageId);
    }

    public List<Message> getAllMessages() {

        return repository.findAll();
    }

    public int getMessageCount() {

        return repository.countMessages();
    }
}