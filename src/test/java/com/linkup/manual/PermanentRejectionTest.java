package com.linkup.manual;

import com.linkup.model.SendRequest;
import com.linkup.client.PersistentMessageClient;
import com.linkup.model.Acknowledgment;
import com.linkup.model.FailedMessage;

public class PermanentRejectionTest {

    public static void main(String[] args) {

        try {

            PersistentMessageClient client =
                    new PersistentMessageClient(
                            "http://localhost:8080",
                            "Dana"
                    );

            int pendingBefore =
                    client.getPendingMessageCount();

            int failedBefore =
                    client.getFailedMessageCount();

            System.out.println("==============================");
            System.out.println("PERMANENT REJECTION TEST");
            System.out.println("==============================");

            // STEP 1: Create the original message

            SendRequest original = client.createMessage(
                    "Ahmed",
                    "Original message content"
            );

            System.out.println(
                    "Message ID: " + original.getMessageId()
            );

            Acknowledgment first =
                    client.sendMessage(original);

            if (!first.isSuccess()) {

                System.out.println(
                        "TEST FAILED: Original message not accepted."
                );

                return;
            }

            System.out.println(
                    "Original message accepted successfully."
            );

            // STEP 2: Create a conflicting message
            // using the same message ID

            SendRequest conflicting = new SendRequest(
                    original.getMessageId(),
                    original.getSenderId(),
                    original.getReceiverId(),
                    "Different conflicting message content",
                    original.getTimestamp()
            );

            System.out.println("\nSending conflicting message...");

            Acknowledgment second =
                    client.sendMessage(conflicting);

            // STEP 3: Check outgoing queue

            boolean stillQueued =
                    client.getPendingMessages()
                    .stream()
                    .anyMatch(m -> m.getMessageId().equals(
                            original.getMessageId()
                    ));

            // STEP 4: Check failed message storage

            FailedMessage archived =
                    client.getFailedMessages()
                    .stream()
                    .filter(m -> m.getMessageId().equals(
                            original.getMessageId()
                    ))
                    .findFirst()
                    .orElse(null);

            boolean archivedCorrectly =
                    archived != null
                    && archived.getContent().equals(
                            conflicting.getContent()
                    )
                    && archived.getFailureReason().equals(
                            "PERMANENT_REJECTION:409"
                    );

            int pendingAfter =
                    client.getPendingMessageCount();

            int failedAfter =
                    client.getFailedMessageCount();

            // STEP 5: Display final results

            System.out.println("\n==============================");
            System.out.println("FINAL RESULTS");
            System.out.println("==============================");

            System.out.println(
                    "Original message accepted: "
                    + first.isSuccess()
            );

            System.out.println(
                    "Conflicting message accepted: "
                    + second.isSuccess()
            );

            System.out.println(
                    "Rejection reason: "
                    + second.getDescription()
            );

            System.out.println(
                    "Conflicting message still queued: "
                    + stillQueued
            );

            System.out.println(
                    "Conflicting message archived correctly: "
                    + archivedCorrectly
            );

            System.out.println(
                    "Pending messages before: "
                    + pendingBefore
            );

            System.out.println(
                    "Pending messages after: "
                    + pendingAfter
            );

            System.out.println(
                    "Failed messages before: "
                    + failedBefore
            );

            System.out.println(
                    "Failed messages after: "
                    + failedAfter
            );

            if (first.isSuccess()
                    && !second.isSuccess()
                    && !stillQueued
                    && archivedCorrectly
                    && pendingAfter == pendingBefore
                    && failedAfter == failedBefore + 1) {

                System.out.println("==============================");

                System.out.println(
                        "PERMANENT REJECTION TEST PASSED"
                );

                System.out.println("==============================");

            } else {

                System.out.println(
                        "PERMANENT REJECTION TEST FAILED"
                );
            }

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            System.out.println("Test interrupted.");

        } catch (Exception e) {

            e.printStackTrace();
        }
    }
}