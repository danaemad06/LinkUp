package com.linkup.manual;

import com.linkup.model.SendRequest;
import com.linkup.client.ClientDatabase;
import com.linkup.client.OutgoingMessageRepository;
import com.linkup.client.PersistentMessageClient;
import com.linkup.client.ReliableMessageClient;
import com.linkup.model.Acknowledgment;

public class QueueDuplicateRecoveryTest {

    public static void main(String[] args) {

        String serverUrl = "http://localhost:8080";

        ClientDatabase database =
                new ClientDatabase("Dana");

        OutgoingMessageRepository repository =
                new OutgoingMessageRepository(database);

        ReliableMessageClient reliableClient =
                new ReliableMessageClient(serverUrl);

        System.out.println("==============================");
        System.out.println("DUPLICATE RECOVERY TEST");
        System.out.println("==============================");

        SendRequest message = reliableClient.createMessage(
                "Dana",
                "Ahmed",
                "Testing recovery after lost acknowledgment"
        );

        System.out.println(
                "Message ID: " + message.getMessageId()
        );

        try {

            // Step 1: Save message locally

            repository.saveMessage(message);

            System.out.println(
                    "Message saved in outgoing queue."
            );

            // Step 2: Send message to server

            Acknowledgment firstAck =
                    reliableClient.sendWithRetry(message);

            if (!firstAck.isSuccess()) {

                System.out.println(
                        "TEST FAILED: Initial transmission failed."
                );

                return;
            }

            System.out.println(
                    "Server successfully stored message."
            );

            // Step 3: Simulate lost acknowledgment
            // Do not remove the message from the queue

            System.out.println(
                    "Simulating lost acknowledgment..."
            );

            System.out.println(
                    "Message still queued: "
                    + repository.containsMessage(
                            message.getMessageId()
                    )
            );

            // Step 4: Create a new client instance

            PersistentMessageClient recoveredClient =
                    new PersistentMessageClient(
                            serverUrl,
                            "Dana"
                    );

            System.out.println(
                    "\nRetrying original message..."
            );

            // Step 5: Recover pending messages

            recoveredClient.retryPendingMessages();

            boolean stillQueued =
                    repository.containsMessage(
                            message.getMessageId()
                    );

            System.out.println("\nFINAL RESULT");

            System.out.println(
                    "Message still queued: " + stillQueued
            );

            System.out.println(
                    "Remaining pending messages: "
                    + recoveredClient.getPendingMessageCount()
            );

            System.out.println("==============================");

            if (!stillQueued) {

                System.out.println(
                        "QUEUE RECOVERY PASSED"
                );

                System.out.println(
                        "Verify server duplicate count in Chrome."
                );

            } else {

                System.out.println(
                        "DUPLICATE RECOVERY TEST FAILED"
                );
            }

            System.out.println("==============================");

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            System.out.println("Test interrupted.");
        }
    }
}