package com.linkup.client;

import com.linkup.model.SendRequest;
import com.linkup.model.Acknowledgment;

import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import java.io.IOException;
import java.time.Duration;
import java.util.UUID;

public class ReliableMessageClient {

    private static final int MAX_ATTEMPTS = 5;
    private static final int RETRY_DELAY_MS = 2000;

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String serverUrl;

    public ReliableMessageClient(String serverUrl) {

        this.serverUrl = serverUrl;

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();

        this.objectMapper = new ObjectMapper();
    }

    // Create a message with a unique ID
    public SendRequest createMessage(
            String senderId,
            String receiverId,
            String content) {

        return new SendRequest(
                UUID.randomUUID().toString(),
                senderId,
                receiverId,
                content,
                System.currentTimeMillis()
        );
    }

    // Send a message with automatic retransmission
    public Acknowledgment sendWithRetry(
            SendRequest message) throws InterruptedException {

        // Serialize once to preserve the original message
        String json = objectMapper.writeValueAsString(message);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(serverUrl + "/api/messages/send"))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        for (int attempt = 1;
                attempt <= MAX_ATTEMPTS;
                attempt++) {

            System.out.println(
                    "Sending message: " + message.getMessageId()
            );

            System.out.println(
                    "Attempt " + attempt + "/" + MAX_ATTEMPTS
            );

            try {

                HttpResponse<String> response =
                        httpClient.send(
                                request,
                                HttpResponse.BodyHandlers.ofString()
                        );

                int status = response.statusCode();

                // Successful HTTP response
                if (status == 200) {

                    Acknowledgment acknowledgment =
                            objectMapper.readValue(
                                    response.body(),
                                    Acknowledgment.class
                            );

                    if (acknowledgment.isSuccess()
                            && message.getMessageId().equals(
                                    acknowledgment.getMessageId())) {

                        System.out.println(
                                "Acknowledgment received!"
                        );

                        return acknowledgment;
                    }

                    System.out.println(
                            "Invalid acknowledgment. Retrying..."
                    );
                } else if (status == 400 || status == 409) {

                    System.out.println(
                            "Permanent rejection: HTTP " + status
                    );

                    return new Acknowledgment(
                            message.getMessageId(),
                            false,
                            null,
                            "PERMANENT_REJECTION:" + status,
                            System.currentTimeMillis()
                    );

                } else if (status == 408 || status == 429) {

                    System.out.println(
                            "Temporary rejection: HTTP " + status
                    );

                } else if (status >= 400 && status < 500) {

                    System.out.println(
                            "Request rejected: HTTP " + status
                    );

                    return new Acknowledgment(
                            message.getMessageId(),
                            false,
                            null,
                            "Request rejected: HTTP " + status,
                            System.currentTimeMillis()
                    );

                }
                

                // Other unsuccessful responses
                else {

                    System.out.println(
                            "Unexpected HTTP response: " + status
                    );
                }

            } catch (IOException e) {

                System.out.println(
                        "Connection failed: " + e.getMessage()
                );

            } catch (tools.jackson.core.JacksonException e) {

                System.out.println(
                        "Invalid server response. Retrying..."
                );
            }

            // Wait before retransmitting
            if (attempt < MAX_ATTEMPTS) {

                System.out.println(
                		"Retrying in 2 seconds..."
                );

                Thread.sleep(RETRY_DELAY_MS);
            }
        }

        // All attempts failed
        return new Acknowledgment(
                message.getMessageId(),
                false,
                null,
                "No acknowledgment received after "
                        + MAX_ATTEMPTS + " attempts",
                System.currentTimeMillis()
        );
    }
}