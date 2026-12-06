package com.linkup.manual;

import com.linkup.model.SendRequest;
import com.linkup.client.ConnectionManager;
import com.linkup.client.PersistentMessageClient;
import com.linkup.model.Acknowledgment;

public class AutomaticRecoveryTest {

    public static void main(String[] args) {

        try (ConnectionManager manager =
                new ConnectionManager(
                        "http://localhost:8080",
                        "Dana"
                )) {

            PersistentMessageClient client =
                    manager.getOutgoingClient();

            System.out.println("==============================");
            System.out.println("AUTOMATIC RECOVERY TEST");
            System.out.println("==============================");

            SendRequest message = client.createMessage(
                    "Ahmed",
                    "Testing automatic recovery after reconnection"
            );

            System.out.println(
                    "Message ID: " + message.getMessageId()
            );

            Acknowledgment acknowledgment =
                    client.sendMessage(message);

            if (acknowledgment.isSuccess()) {

                System.out.println(
                        "TEST INVALID: Server must initially be offline."
                );

                return;
            }

            boolean queued = client.getPendingMessages()
                    .stream()
                    .anyMatch(m -> m.getMessageId().equals(
                            message.getMessageId()
                    ));

            if (!queued) {

                System.out.println(
                        "TEST FAILED: Message was not retained."
                );

                return;
            }

            System.out.println(
                    "Pending messages: "
                    + client.getPendingMessageCount()
            );

            System.out.println(
                    "Message safely stored while offline."
            );

            manager.start();

            System.out.println("==============================");
            System.out.println("START THE SERVER NOW");
            System.out.println("==============================");

            // Wait up to 3 minutes for automatic recovery

            for (int i = 0; i < 90; i++) {

                Thread.sleep(2000);

                boolean stillQueued =
                        client.getPendingMessages()
                        .stream()
                        .anyMatch(m -> m.getMessageId().equals(
                                message.getMessageId()
                        ));

                if (manager.isConnected() && !stillQueued) {

                    System.out.println("\nFINAL RESULT");

                    System.out.println(
                            "Server connected: true"
                    );

                    System.out.println(
                            "Message still queued: false"
                    );

                    System.out.println(
                            "Pending messages: "
                            + client.getPendingMessageCount()
                    );

                    System.out.println("==============================");

                    System.out.println(
                            "AUTOMATIC RECOVERY TEST PASSED"
                    );

                    System.out.println("==============================");

                    return;
                }
            }

            System.out.println(
                    "AUTOMATIC RECOVERY TEST FAILED: Timeout"
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            System.out.println("Test interrupted.");
        }
    }
}