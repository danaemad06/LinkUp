package com.linkup.manual;

import java.util.UUID;

import com.linkup.client.MessageSyncClient;
import com.linkup.client.PersistentMessageClient;
import com.linkup.model.Acknowledgment;
import com.linkup.model.MessageStatus;
import com.linkup.model.SendRequest;

public class FinalMessagingTest {

    private static int passed = 0;
    private static int failed = 0;

    private static void check(
            String description, boolean condition) {

        if (condition) {

            passed++;

            System.out.println(
                    "[PASS] " + description
            );

        } else {

            failed++;

            System.out.println(
                    "[FAIL] " + description
            );
        }
    }

    public static void main(String[] args) {

        try {

            String serverUrl =
                    "http://localhost:8080";

            String testId =
                    UUID.randomUUID().toString();

            String senderId = "Dana_" + testId;

            String receiverId = "Ahmed_" + testId;

            PersistentMessageClient sender =
                    new PersistentMessageClient(
                            serverUrl,
                            senderId
                    );

            MessageSyncClient receiver =
                    new MessageSyncClient(
                            serverUrl,
                            receiverId
                    );

            System.out.println("==============================");
            System.out.println("FINAL MESSAGING REGRESSION TEST");
            System.out.println("==============================");

            // TEST 1: Create message

            SendRequest message =
                    sender.createMessage(
                            receiverId,
                            "Final LinkUp messaging test"
                    );

            check(
                    "Unique message ID generated",
                    message.getMessageId() != null
                    && !message.getMessageId().isBlank()
            );

            check(
                    "Correct sender and receiver",
                    message.getSenderId().equals(senderId)
                    && message.getReceiverId().equals(receiverId)
            );

            // TEST 2: Send message

            Acknowledgment acknowledgment =
                    sender.sendMessage(message);

            check(
                    "Server accepted message",
                    acknowledgment.isSuccess()
            );

            check(
                    "Server returned matching message ID",
                    message.getMessageId().equals(
                            acknowledgment.getMessageId()
                    )
            );

            check(
                    "Message status is SENT",
                    acknowledgment.getStatus()
                            == MessageStatus.SENT
            );

            check(
                    "Accepted message removed from outgoing queue",
                    sender.getPendingMessageCount() == 0
            );

            // TEST 3: Offline recipient

            check(
                    "Recipient has not received message yet",
                    receiver.getLocalMessageCount() == 0
            );

            check(
                    "Undelivered message available on server",
                    receiver.fetchUndeliveredMessages()
                            .stream()
                            .anyMatch(m ->
                                m.getMessageId().equals(
                                    message.getMessageId()
                                )
                            )
            );

            // TEST 4: Recipient synchronization

            receiver.synchronizeMessages();

            check(
                    "Recipient stored message locally",
                    receiver.getLocalMessages()
                            .stream()
                            .anyMatch(m ->
                                m.getMessageId().equals(
                                    message.getMessageId()
                                )
                            )
            );

            check(
                    "Recipient stored exactly one message",
                    receiver.getLocalMessageCount() == 1
            );

            check(
                    "Delivery acknowledgment removed message "
                    + "from undelivered list",
                    receiver.fetchUndeliveredMessages()
                            .isEmpty()
            );

            // TEST 5: Retransmit identical message

            Acknowledgment duplicate =
                    sender.sendMessage(message);

            check(
                    "Identical retransmission accepted",
                    duplicate.isSuccess()
            );

            check(
                    "Original delivery status preserved",
                    duplicate.getStatus()
                            == MessageStatus.DELIVERED
            );

            check(
                    "Duplicate removed from outgoing queue",
                    sender.getPendingMessageCount() == 0
            );

            // TEST 6: Synchronize again

            receiver.synchronizeMessages();

            check(
                    "No duplicate stored on recipient",
                    receiver.getLocalMessageCount() == 1
            );

            // TEST 7: Conflicting message

            SendRequest conflicting =
                    new SendRequest(
                            message.getMessageId(),
                            senderId,
                            receiverId,
                            "Conflicting message content",
                            message.getTimestamp()
                    );

            Acknowledgment rejected =
                    sender.sendMessage(conflicting);

            check(
                    "Conflicting message rejected",
                    !rejected.isSuccess()
            );

            check(
                    "Correct permanent rejection reason",
                    "PERMANENT_REJECTION:409".equals(
                            rejected.getDescription()
                    )
            );

            check(
                    "Rejected message removed from queue",
                    sender.getPendingMessageCount() == 0
            );

            check(
                    "Rejected message archived",
                    sender.getFailedMessageCount() == 1
            );

            // TEST 8: Reopen client databases

            PersistentMessageClient reopenedSender =
                    new PersistentMessageClient(
                            serverUrl,
                            senderId
                    );

            MessageSyncClient reopenedReceiver =
                    new MessageSyncClient(
                            serverUrl,
                            receiverId
                    );

            check(
                    "Failed message survives client reopening",
                    reopenedSender.getFailedMessageCount() == 1
            );

            check(
                    "Received message survives client reopening",
                    reopenedReceiver.getLocalMessageCount() == 1
            );

            check(
                    "Original message content preserved",
                    reopenedReceiver.getLocalMessages()
                            .get(0)
                            .getContent()
                            .equals(message.getContent())
            );

            // FINAL RESULTS

            System.out.println("\n==============================");
            System.out.println("FINAL REGRESSION RESULTS");
            System.out.println("==============================");

            System.out.println(
                    "Total tests: " + (passed + failed)
            );

            System.out.println(
                    "Passed: " + passed
            );

            System.out.println(
                    "Failed: " + failed
            );

            if (failed == 0) {

                System.out.println("==============================");

                System.out.println(
                        "ALL REGRESSION TESTS PASSED"
                );

                System.out.println("==============================");

            } else {

                System.out.println(
                        "REGRESSION TEST FAILED"
                );
            }

        } catch (Exception e) {

            System.out.println(
                    "REGRESSION TEST FAILED: "
                    + e.getMessage()
            );

            e.printStackTrace();
        }
    }
}