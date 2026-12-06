
package com.linkup.manual;

import com.linkup.client.PersistentMessageClient;
import com.linkup.model.SendRequest;

import java.util.List;

public class OutgoingQueueRecoveryTest {

    public static void main(String[] args) {

        PersistentMessageClient client =
                new PersistentMessageClient(
                        "http://localhost:8080",
                        "Dana"
                );

        System.out.println("==============================");
        System.out.println("QUEUE RECOVERY TEST");
        System.out.println("==============================");

        List<SendRequest> pendingMessages =
                client.getPendingMessages();

        int before = client.getPendingMessageCount();

        System.out.println(
                "Pending messages before recovery: " + before
        );

        if (before == 0) {

            System.out.println("TEST FAILED: No pending messages.");
            return;
        }

        System.out.println("\nRECOVERED LOCAL MESSAGES");

        for (SendRequest message : pendingMessages) {

            System.out.println(
                    "Message ID: " + message.getMessageId()
            );

            System.out.println(
                    "Sender: " + message.getSenderId()
            );

            System.out.println(
                    "Receiver: " + message.getReceiverId()
            );

            System.out.println(
                    "Content: " + message.getContent()
            );

            System.out.println("------------------------------");
        }

        try {

            client.retryPendingMessages();

            int after = client.getPendingMessageCount();

            System.out.println("\nFINAL RESULT");

            System.out.println(
                    "Pending messages before: " + before
            );

            System.out.println(
                    "Pending messages after: " + after
            );

            System.out.println(
                    "Messages recovered: " + (before - after)
            );

            System.out.println("==============================");

            if (before > 0 && after == 0) {

                System.out.println(
                        "QUEUE RECOVERY TEST PASSED"
                );

            } else {

                System.out.println(
                        "QUEUE RECOVERY TEST FAILED"
                );
            }

            System.out.println("==============================");

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            System.out.println("Recovery interrupted.");
        }
    }
}