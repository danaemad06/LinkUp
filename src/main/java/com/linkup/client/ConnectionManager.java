package com.linkup.client;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import java.time.Duration;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ConnectionManager implements AutoCloseable {

    private static final int CHECK_INTERVAL_SECONDS = 5;

    private final String serverUrl;

    private final String userId;

    private final HttpClient httpClient;

    private final PersistentMessageClient outgoingClient;

    private final MessageSyncClient incomingClient;

    private ScheduledExecutorService scheduler;

    private volatile boolean connected = false;

    public ConnectionManager(
            String serverUrl, String userId) {

        this.serverUrl = serverUrl;

        this.userId = userId;

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();

        this.outgoingClient =
                new PersistentMessageClient(
                        serverUrl,
                        userId
                );

        this.incomingClient =
                new MessageSyncClient(
                        serverUrl,
                        userId
                );
    }

    // Check whether the messaging server is available

    public boolean isServerAvailable()
            throws InterruptedException {

        try {

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(
                            serverUrl
                            + "/api/messages/sync/"
                            + userId
                    ))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();

            HttpResponse<Void> response =
                    httpClient.send(
                            request,
                            HttpResponse.BodyHandlers.discarding()
                    );

            return response.statusCode() == 200;

        } catch (java.io.IOException e) {

            return false;
        }
    }

    // Start automatic connection monitoring

    public synchronized void start() {

        if (scheduler != null
                && !scheduler.isShutdown()) {

            return;
        }

        scheduler =
                Executors.newSingleThreadScheduledExecutor();

        System.out.println("==============================");
        System.out.println("CONNECTION MANAGER STARTED");
        System.out.println("User: " + userId);
        System.out.println("Checking every 5 seconds");
        System.out.println("==============================");

        scheduler.scheduleWithFixedDelay(
                this::checkConnection,
                0,
                CHECK_INTERVAL_SECONDS,
                TimeUnit.SECONDS
        );
    }

    // Check connection and recover messages

    private void checkConnection() {

        try {

            boolean available = isServerAvailable();

            if (!available) {

                if (connected) {

                    System.out.println(
                            "Connection lost."
                    );
                }

                connected = false;

                System.out.println(
                        "Server offline. Waiting..."
                );

                return;
            }

            if (!connected) {

                connected = true;

                System.out.println("==============================");
                System.out.println("SERVER CONNECTED");
                System.out.println("==============================");
            }

            // Recover pending outgoing messages

            if (outgoingClient.getPendingMessageCount() > 0) {

                System.out.println(
                        "Recovering pending outgoing messages..."
                );

                outgoingClient.retryPendingMessages();
            }

            // Synchronize incoming messages

            incomingClient.synchronizeMessages();

        } catch (InterruptedException e) {

            connected = false;

            Thread.currentThread().interrupt();

        } catch (Exception e) {

            connected = false;

            System.out.println(
                    "Connection or synchronization error: "
                    + e.getMessage()
            );
        }
    }

    // Return the latest connection status

    public boolean isConnected() {

        return connected;
    }

    // Access the persistent outgoing client

    public PersistentMessageClient getOutgoingClient() {

        return outgoingClient;
    }

    // Access the incoming synchronization client

    public MessageSyncClient getIncomingClient() {

        return incomingClient;
    }

    // Stop automatic monitoring

    public synchronized void stop() {

        if (scheduler != null) {

            scheduler.shutdownNow();
        }

        connected = false;

        System.out.println(
                "Connection manager stopped."
        );
    }

    @Override
    public void close() {

        stop();
    }
}