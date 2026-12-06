package com.linkup.manual;

import com.linkup.model.SendRequest;
import com.linkup.client.PersistentMessageClient;
import com.linkup.model.Acknowledgment;

public class OfflineQueueTest {

    public static void main(String[] args) {

        PersistentMessageClient client =
                new PersistentMessageClient(
                        "http://localhost:8080",
                        "Dana"
                );

        System.out.println("==============================");
        System.out.println("OFFLINE QUEUE TEST");
        System.out.println("==============================");

        int before = client.getPendingMessageCount();

        System.out.println(
                "Pending messages before: " + before
        );

        SendRequest message = client.createMessage(
                "Ahmed",
                "Testing message retention while server is offline"
        );

        System.out.println(
                "Message ID: " + message.getMessageId()
        );

        try {

            Acknowledgment acknowledgment =
                    client.sendMessage(message);

            int after = client.getPendingMessageCount();

            boolean stillQueued =
                    client.getPendingMessages()
                    .stream()
                    .anyMatch(m -> m.getMessageId().equals(
                            message.getMessageId()
                    ));

            System.out.println("\nFINAL RESULT");

            System.out.println(
                    "Transmission successful: "
                    + acknowledgment.isSuccess()
            );

            System.out.println(
                    "Description: "
                    + acknowledgment.getDescription()
            );

            System.out.println(
                    "Pending messages before: " + before
            );

            System.out.println(
                    "Pending messages after: " + after
            );

            System.out.println(
                    "Message still queued: " + stillQueued
            );

            System.out.println("==============================");

            if (!acknowledgment.isSuccess()
                    && stillQueued
                    && after == before + 1) {

                System.out.println(
                        "OFFLINE QUEUE TEST PASSED"
                );

            } else {

                System.out.println(
                        "OFFLINE QUEUE TEST FAILED"
                );
            }

            System.out.println("==============================");

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            System.out.println("Transmission interrupted.");
        }
    }
}