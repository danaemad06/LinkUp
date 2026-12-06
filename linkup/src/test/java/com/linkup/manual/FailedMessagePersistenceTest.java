package com.linkup.manual;

import com.linkup.client.PersistentMessageClient;
import com.linkup.model.FailedMessage;

import java.util.List;

public class FailedMessagePersistenceTest {

    public static void main(String[] args) {

        try {

            PersistentMessageClient client =
                    new PersistentMessageClient(
                            "http://localhost:8080",
                            "Dana"
                    );

            System.out.println("==============================");
            System.out.println("FAILED MESSAGE PERSISTENCE TEST");
            System.out.println("==============================");

            List<FailedMessage> failedMessages =
                    client.getFailedMessages();

            int failedBefore =
                    client.getFailedMessageCount();

            int pendingBefore =
                    client.getPendingMessageCount();

            System.out.println(
                    "Stored failed messages: " + failedBefore
            );

            System.out.println(
                    "Pending outgoing messages: " + pendingBefore
            );

            if (failedMessages.isEmpty()) {

                System.out.println(
                        "TEST FAILED: No archived messages found."
                );

                return;
            }

            boolean allExcluded = true;

            for (FailedMessage message : failedMessages) {

                System.out.println("\n------------------------------");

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

                System.out.println(
                        "Original timestamp: "
                        + message.getTimestamp()
                );

                System.out.println(
                        "Failure reason: "
                        + message.getFailureReason()
                );

                System.out.println(
                        "Failed at: " + message.getFailedAt()
                );

                boolean stillQueued =
                        client.getPendingMessages()
                        .stream()
                        .anyMatch(m -> m.getMessageId().equals(
                                message.getMessageId()
                        ));

                System.out.println(
                        "Still in outgoing queue: " + stillQueued
                );

                if (stillQueued) {

                    allExcluded = false;
                }
            }

            System.out.println("\nRunning outgoing queue recovery...");

            client.retryPendingMessages();

            int failedAfter =
                    client.getFailedMessageCount();

            boolean sameArchivedMessages =
                    failedMessages.stream().allMatch(original ->
                        client.getFailedMessages().stream()
                        .anyMatch(current ->
                            current.getMessageId().equals(
                                original.getMessageId()
                            )
                            && current.getContent().equals(
                                original.getContent()
                            )
                            && current.getFailureReason().equals(
                                original.getFailureReason()
                            )
                            && current.getFailedAt()
                                == original.getFailedAt()
                        )
                    );

            System.out.println("\n==============================");
            System.out.println("FINAL RESULTS");
            System.out.println("==============================");

            System.out.println(
                    "Failed messages before: " + failedBefore
            );

            System.out.println(
                    "Failed messages after: " + failedAfter
            );

            System.out.println(
                    "Failed messages excluded from queue: "
                    + allExcluded
            );

            System.out.println(
                    "Archived messages unchanged: "
                    + sameArchivedMessages
            );

            if (failedBefore > 0
                    && failedBefore == failedAfter
                    && allExcluded
                    && sameArchivedMessages) {

                System.out.println("==============================");

                System.out.println(
                        "FAILED MESSAGE PERSISTENCE TEST PASSED"
                );

                System.out.println("==============================");

            } else {

                System.out.println(
                        "FAILED MESSAGE PERSISTENCE TEST FAILED"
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