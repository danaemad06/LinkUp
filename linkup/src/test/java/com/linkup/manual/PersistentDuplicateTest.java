package com.linkup.manual;

import com.linkup.client.ReceivedMessageStore;
import com.linkup.model.Message;
import com.linkup.model.MessageStatus;

public class PersistentDuplicateTest {

    public static void main(String[] args) {

        ReceivedMessageStore store =
                new ReceivedMessageStore("Ahmed");

        Message message = new Message(
                "persistent-test-001",
                "Dana",
                "Ahmed",
                "Testing duplicate prevention after restart",
                1796570000000L,
                MessageStatus.SENT
        );

        System.out.println("==============================");
        System.out.println("PERSISTENT DUPLICATE TEST");
        System.out.println("==============================");

        int countBefore = store.getMessageCount();

        boolean alreadyExists =
                store.containsMessage(message.getMessageId());

        System.out.println(
                "Previously stored: " + alreadyExists
        );

        System.out.println(
                "Messages before: " + countBefore
        );

        boolean accepted = store.receiveMessage(message);

        int countAfter = store.getMessageCount();

        System.out.println("Accepted: " + accepted);

        System.out.println(
                "Messages after: " + countAfter
        );

        Message stored =
                store.getMessage(message.getMessageId());

        System.out.println("\nSTORED MESSAGE");

        System.out.println(
                "Message ID: " + stored.getMessageId()
        );

        System.out.println(
                "Content: " + stored.getContent()
        );

        System.out.println("==============================");

        if (!alreadyExists
                && accepted
                && countAfter == countBefore + 1) {

            System.out.println("FIRST TRANSMISSION PASSED");

        } else if (alreadyExists
                && !accepted
                && countAfter == countBefore) {

            System.out.println("PERSISTENCE TEST PASSED");

        } else {

            System.out.println("TEST FAILED");
        }

        System.out.println("==============================");
    }
}