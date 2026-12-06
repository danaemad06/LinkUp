package com.linkup.manual;

import com.linkup.model.SendRequest;
import com.linkup.client.PersistentMessageClient;
import com.linkup.model.Acknowledgment;
import com.linkup.model.MessageStatus;

public class PersistentClientTest {

    public static void main(String[] args) {

        PersistentMessageClient client =
                new PersistentMessageClient(
                        "http://localhost:8080",
                        "Dana"
                );

        System.out.println("==============================");
        System.out.println("PERSISTENT CLIENT TEST");
        System.out.println("==============================");

        int before = client.getPendingMessageCount();

        System.out.println(
                "Pending messages before: " + before
        );

        SendRequest message = client.createMessage(
                "Ahmed",
                "Testing persistent outgoing queue"
        );

        System.out.println(
                "Message ID: " + message.getMessageId()
        );

        try {

            Acknowledgment acknowledgment =
                    client.sendMessage(message);

            int after = client.getPendingMessageCount();

            System.out.println("\nFINAL RESULT");

            System.out.println(
                    "Success: " + acknowledgment.isSuccess()
            );

            System.out.println(
                    "Status: " + acknowledgment.getStatus()
            );

            System.out.println(
                    "Description: "
                    + acknowledgment.getDescription()
            );

            System.out.println(
                    "Pending messages after: " + after
            );

            boolean stillQueued =
                    client.getPendingMessages()
                    .stream()
                    .anyMatch(m -> m.getMessageId().equals(
                            message.getMessageId()
                    ));

            System.out.println(
                    "Message still queued: " + stillQueued
            );

            System.out.println("==============================");

            if (acknowledgment.isSuccess()
                    && message.getMessageId().equals(
                            acknowledgment.getMessageId())
                    && acknowledgment.getStatus()
                            == MessageStatus.SENT
                    && !stillQueued
                    && after == before) {

                System.out.println("ONLINE TRANSMISSION TEST PASSED");

            } else {

                System.out.println("ONLINE TRANSMISSION TEST FAILED");
            }

            System.out.println("==============================");

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            System.out.println("Transmission interrupted.");
        }
    }
}