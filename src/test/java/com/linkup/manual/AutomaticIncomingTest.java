package com.linkup.manual;

import com.linkup.client.ConnectionManager;
import com.linkup.client.MessageSyncClient;
import com.linkup.model.Message;

import java.util.List;

public class AutomaticIncomingTest {

    public static void main(String[] args) {

        try (ConnectionManager manager =
                new ConnectionManager(
                        "http://localhost:8080",
                        "Ahmed"
                )) {

            MessageSyncClient client =
                    manager.getIncomingClient();

            System.out.println("==============================");
            System.out.println("AUTOMATIC INCOMING MESSAGE TEST");
            System.out.println("==============================");

            int before = client.getLocalMessageCount();

            System.out.println(
                    "Local messages before: " + before
            );

            manager.start();

            System.out.println(
                    "Waiting for automatic incoming messages..."
            );

            // Wait up to 3 minutes

            for (int i = 0; i < 90; i++) {

                Thread.sleep(2000);

                List<Message> messages =
                        client.getLocalMessages();

                long testMessages = messages.stream()
                        .filter(m -> m.getContent().equals(
                                "Automatic incoming test 1"
                        ) || m.getContent().equals(
                                "Automatic incoming test 2"
                        ) || m.getContent().equals(
                                "Automatic incoming test 3"
                        ))
                        .map(Message::getContent)
                        .distinct()
                        .count();

                if (testMessages == 3
                        && messages.size() >= before + 3) {

                    System.out.println("\nFINAL RESULT");

                    System.out.println(
                            "Server connected: "
                            + manager.isConnected()
                    );

                    System.out.println(
                            "Local messages before: " + before
                    );

                    System.out.println(
                            "Local messages after: "
                            + messages.size()
                    );

                    System.out.println(
                            "Test messages received: "
                            + testMessages
                    );

                    System.out.println("==============================");

                    System.out.println(
                            "AUTOMATIC INCOMING TEST PASSED"
                    );

                    System.out.println("==============================");

                    return;
                }
            }

            System.out.println(
                    "AUTOMATIC INCOMING TEST FAILED: Timeout"
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            System.out.println("Test interrupted.");
        }
    }
}