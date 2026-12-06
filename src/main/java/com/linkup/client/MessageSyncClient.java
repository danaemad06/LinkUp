package com.linkup.client;

import com.linkup.model.Message;
import com.linkup.model.MessageStatus;
import com.linkup.model.DeliveryRequest;
import com.linkup.model.Acknowledgment;

import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import java.time.Duration;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class MessageSyncClient {

    private final String serverUrl;
    private final String userId;

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    private final ReceivedMessageStore receivedStore;

    public MessageSyncClient(String serverUrl, String userId) {

        this.serverUrl = serverUrl;
        this.userId = userId;

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();

        this.objectMapper = new ObjectMapper();

        this.receivedStore =
                new ReceivedMessageStore(userId);
    }

    // Retrieve missed messages from the server
    public List<Message> fetchUndeliveredMessages()
            throws IOException, InterruptedException {

        String url = serverUrl
                + "/api/messages/sync/"
                + userId;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build();

        HttpResponse<String> response =
                httpClient.send(
                        request,
                        HttpResponse.BodyHandlers.ofString()
                );

        if (response.statusCode() != 200) {

            throw new IOException(
                    "Synchronization failed: HTTP "
                    + response.statusCode()
            );
        }

        Message[] messages = objectMapper.readValue(
                response.body(),
                Message[].class
        );

        return List.of(messages);
    }

    // Send a delivery acknowledgment to the server
    public boolean acknowledgeDelivery(String messageId)
            throws IOException, InterruptedException {

        DeliveryRequest deliveryRequest =
                new DeliveryRequest(messageId, userId);

        String json =
                objectMapper.writeValueAsString(deliveryRequest);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                        serverUrl + "/api/messages/ack"
                ))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        HttpResponse<String> response =
                httpClient.send(
                        request,
                        HttpResponse.BodyHandlers.ofString()
                );

        if (response.statusCode() != 200) {

            System.out.println(
                    "Delivery acknowledgment failed: HTTP "
                    + response.statusCode()
            );

            return false;
        }

        Acknowledgment acknowledgment =
                objectMapper.readValue(
                        response.body(),
                        Acknowledgment.class
                );

        boolean valid = acknowledgment != null
                && acknowledgment.isSuccess()
                && messageId.equals(
                        acknowledgment.getMessageId()
                )
                && (
                    acknowledgment.getStatus()
                        == MessageStatus.DELIVERED
                    ||
                    acknowledgment.getStatus()
                        == MessageStatus.READ
                );

        if (valid) {

            System.out.println(
                    "Delivery acknowledged: " + messageId
            );

            return true;
        }

        System.out.println(
                "Invalid delivery acknowledgment: " + messageId
        );

        return false;
    }

    // Synchronize, store and acknowledge missed messages
    public List<Message> synchronizeMessages()
            throws IOException, InterruptedException {

        System.out.println(
                "Synchronizing messages for " + userId
        );

        List<Message> serverMessages =
                fetchUndeliveredMessages();

        List<Message> newMessages = new ArrayList<>();

        int acknowledgedCount = 0;
        int failedAcknowledgments = 0;

        System.out.println(
                "Messages received from server: "
                + serverMessages.size()
        );

        for (Message message : serverMessages) {

            // Store the message before acknowledging it
            boolean accepted =
                    receivedStore.receiveMessage(message);

            if (accepted) {

                newMessages.add(message);
            }

            // Acknowledge both new messages and duplicates
            try {

                boolean acknowledged =
                        acknowledgeDelivery(
                                message.getMessageId()
                        );

                if (acknowledged) {

                    acknowledgedCount++;

                } else {

                    failedAcknowledgments++;
                }

            } catch (IOException |
                     tools.jackson.core.JacksonException e) {

                failedAcknowledgments++;

                System.out.println(
                        "Acknowledgment failed for: "
                        + message.getMessageId()
                );

                System.out.println(
                        "Will be retried during next synchronization."
                );
            }
        }

        System.out.println(
                "New messages stored: "
                + newMessages.size()
        );

        System.out.println(
                "Successfully acknowledged: "
                + acknowledgedCount
        );

        System.out.println(
                "Failed acknowledgments: "
                + failedAcknowledgments
        );

        System.out.println(
                "Total local messages: "
                + receivedStore.getMessageCount()
        );

        return newMessages;
    }

    // Retrieve all locally stored messages
    public List<Message> getLocalMessages() {

        return receivedStore.getAllMessages();
    }

    // Count locally stored messages
    public int getLocalMessageCount() {

        return receivedStore.getMessageCount();
    }
}