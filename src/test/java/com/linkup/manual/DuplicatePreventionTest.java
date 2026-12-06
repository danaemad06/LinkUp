package com.linkup.manual;

import com.linkup.client.ReceivedMessageStore;
import com.linkup.model.Message;
import com.linkup.model.MessageStatus;
import java.util.UUID;

public class DuplicatePreventionTest {

    public static void main(String[] args) {

    	ReceivedMessageStore store =
    	        new ReceivedMessageStore("Ahmed");

    	String testId = UUID.randomUUID().toString();

    	int initialCount = store.getMessageCount();
        long timestamp = System.currentTimeMillis();

        Message message1 = new Message(
        		testId + "-001",
                "Dana",
                "Ahmed",
                "Hello Ahmed!",
                timestamp,
                MessageStatus.SENT
        );

        Message message2 = new Message(
        		testId + "-001",
                "Dana",
                "Ahmed",
                "Hello Ahmed!",
                timestamp,
                MessageStatus.SENT
        );

        Message message3 = new Message(
        		testId + "-002",
                "Dana",
                "Ahmed",
                "This is another message",
                timestamp + 1000,
                MessageStatus.SENT
        );

        System.out.println("==============================");
        System.out.println("DUPLICATE PREVENTION TEST");
        System.out.println("==============================");

        // Test 1: Receive a new message
        System.out.println("\nTEST 1: New message");

        boolean first = store.receiveMessage(message1);

        System.out.println("Accepted: " + first);
        System.out.println("Total: " + store.getMessageCount());

        // Test 2: Receive a duplicate message
        System.out.println("\nTEST 2: Duplicate message");

        boolean second = store.receiveMessage(message2);

        System.out.println("Accepted: " + second);
        System.out.println("Total: " + store.getMessageCount());

        // Test 3: Receive a different message
        System.out.println("\nTEST 3: Different message");

        boolean third = store.receiveMessage(message3);

        System.out.println("Accepted: " + third);
        System.out.println("Total: " + store.getMessageCount());

        // Test 4: Receive the original message again
        System.out.println("\nTEST 4: Repeated duplicate");

        boolean fourth = store.receiveMessage(message1);

        System.out.println("Accepted: " + fourth);
        System.out.println("Total: " + store.getMessageCount());

        // Display all unique messages
        System.out.println("\nSTORED MESSAGES");

        for (Message message : store.getAllMessages()) {

            System.out.println(
                    message.getMessageId()
                    + " | "
                    + message.getContent()
            );
        }

        // Verify final results
        System.out.println("\n==============================");

        if (first
                && !second
                && third
                && !fourth
                && store.getMessageCount() == initialCount + 2) {

            System.out.println("ALL TESTS PASSED");

        } else {

            System.out.println("TEST FAILED");
        }

        System.out.println("==============================");
    }
}