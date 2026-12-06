package com.linkup.manual;

import com.linkup.model.SendRequest;
import com.linkup.client.ReliableMessageClient;
import com.linkup.model.Acknowledgment;

public class ClientTest {

    public static void main(String[] args) {

        ReliableMessageClient client =
                new ReliableMessageClient(
                        "http://localhost:8080"
                );

        SendRequest message = client.createMessage(
                "Dana",
                "Ahmed",
                "Testing automatic retransmission"
        );

        System.out.println("==============================");
        System.out.println("LINKUP CLIENT TEST");
        System.out.println("==============================");

        System.out.println(
                "Message ID: " + message.getMessageId()
        );

        System.out.println(
                "Content: " + message.getContent()
        );

        try {

            Acknowledgment acknowledgment =
                    client.sendWithRetry(message);

            System.out.println("==============================");
            System.out.println("FINAL RESULT");
            System.out.println("==============================");

            System.out.println(
                    "Message ID: " + acknowledgment.getMessageId()
            );

            System.out.println(
                    "Success: " + acknowledgment.isSuccess()
            );

            System.out.println(
                    "Status: " + acknowledgment.getStatus()
            );

            System.out.println(
                    "Description: "
                    + acknowledgment.getDescription()
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            System.out.println("Client was interrupted.");
        }
    }
}