package com.linkup.manual;

import com.linkup.client.MessageSyncClient;
import com.linkup.model.Message;
import java.util.List;

public class MessageSyncTest {

    public static void main(String[] args) {

        MessageSyncClient client =
                new MessageSyncClient(
                        "http://localhost:8080",
                        "Ahmed"
                );

        System.out.println("==============================");
        System.out.println("MESSAGE SYNCHRONIZATION TEST");
        System.out.println("==============================");

        try {

            int before = client.getLocalMessageCount();

            System.out.println(
                    "Local messages before: " + before
            );

            List<Message> newMessages =
                    client.synchronizeMessages();

            System.out.println("\nNEW MESSAGES");

            for (Message message : newMessages) {

                System.out.println(
                        "From: " + message.getSenderId()
                );

                System.out.println(
                        "Content: " + message.getContent()
                );

                System.out.println(
                        "ID: " + message.getMessageId()
                );

                System.out.println("----------------------");
            }

            int after = client.getLocalMessageCount();

            System.out.println(
                    "Local messages after: " + after
            );

            System.out.println("==============================");

            if (after == before + newMessages.size()) {

                System.out.println("SYNCHRONIZATION TEST PASSED");

            } else {

                System.out.println("TEST FAILED");
            }

            System.out.println("==============================");

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            System.out.println("Synchronization interrupted.");

        } catch (Exception e) {

            System.out.println(
                    "Synchronization failed: " + e.getMessage()
            );

            e.printStackTrace();
        }
    }
}