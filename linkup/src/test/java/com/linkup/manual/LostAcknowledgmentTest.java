package com.linkup.manual;

import com.linkup.model.SendRequest;
import com.linkup.client.ReliableMessageClient;
import com.linkup.model.Acknowledgment;

public class LostAcknowledgmentTest {

    public static void main(String[] args) {

        ReliableMessageClient client =
                new ReliableMessageClient(
                        "http://localhost:8080"
                );

        SendRequest message = client.createMessage(
                "Dana",
                "Ahmed",
                "Testing lost acknowledgment"
        );

        System.out.println("==============================");
        System.out.println("LOST ACKNOWLEDGMENT TEST");
        System.out.println("==============================");

        System.out.println(
                "Message ID: " + message.getMessageId()
        );

        try {

            // First transmission
            System.out.println("\nFIRST TRANSMISSION");

            Acknowledgment first =
                    client.sendWithRetry(message);

            System.out.println(
                    "Success: " + first.isSuccess()
            );

            System.out.println(
                    "Description: " + first.getDescription()
            );

            if (!first.isSuccess()) {
                System.out.println(
                        "Initial transmission failed. Test stopped."
                );
                return;
            }

            // Simulate ignoring the first acknowledgment
            System.out.println(
                    "\nSIMULATING LOST ACKNOWLEDGMENT"
            );

            Thread.sleep(2000);

            // Retransmit exactly the same message
            System.out.println("\nSECOND TRANSMISSION");

            Acknowledgment second =
                    client.sendWithRetry(message);

            System.out.println(
                    "Success: " + second.isSuccess()
            );

            System.out.println(
                    "Status: " + second.getStatus()
            );

            System.out.println(
                    "Description: " + second.getDescription()
            );

            if (second.isSuccess()
                    && "Message already accepted".equals(
                            second.getDescription())) {

                System.out.println("\nTEST PASSED");

            } else {

                System.out.println("\nTEST FAILED");
            }

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            System.out.println("Test interrupted.");
        }
    }
}