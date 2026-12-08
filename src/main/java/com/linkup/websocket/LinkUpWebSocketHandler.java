


package com.linkup.websocket;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.linkup.model.Acknowledgment;
import com.linkup.model.Message;
import com.linkup.model.SendRequest;
import com.linkup.service.MessageService;

@Component
public class LinkUpWebSocketHandler extends TextWebSocketHandler {

    private static final Logger logger =
            LoggerFactory.getLogger(LinkUpWebSocketHandler.class);

    private final MessageService messageService;

    private final ObjectMapper objectMapper =
            new ObjectMapper();

    // Stores all active connections.
    private final Map<String, ClientConnection> connections =
            new ConcurrentHashMap<>();

    // Maps each user to their active connection IDs.
    private final Map<String, Set<String>> userConnections =
            new ConcurrentHashMap<>();

    // Server statistics.
    private final AtomicLong messagesReceived =
            new AtomicLong(0);

    private final AtomicLong messagesSent =
            new AtomicLong(0);

    private final long serverStartedAt = System.nanoTime();

    // Constructor injection.
    public LinkUpWebSocketHandler(MessageService messageService) {
        this.messageService = messageService;
    }

    // 1. Register a new connection.
    @Override
    public void afterConnectionEstablished(
            WebSocketSession session) throws Exception {

        String userId = extractUserId(session);

        if (userId == null || userId.isBlank()
                || userId.length() > 100) {

            session.close(CloseStatus.POLICY_VIOLATION);
            logger.warn("Connection rejected: invalid user ID");
            return;
        }

        WebSocketSession safeSession =
                new ConcurrentWebSocketSessionDecorator(
                        session, 10000, 512 * 1024);

        ClientConnection connection =
                new ClientConnection(userId, safeSession);

        connections.put(session.getId(), connection);

        userConnections.computeIfAbsent(
                userId,
                key -> ConcurrentHashMap.newKeySet()
        ).add(session.getId());

        logger.info("User connected: {}", userId);
        logger.info("Active connections: {}", connections.size());
    }

    // 2. Handle incoming WebSocket messages.
    @Override
    protected void handleTextMessage(
            WebSocketSession session,
            TextMessage message) throws Exception {

        ClientConnection connection =
                connections.get(session.getId());

        if (connection == null) {
            sendError(session, "Connection is not registered");
            return;
        }

        JsonNode root;

        try {
            root = objectMapper.readTree(message.getPayload());
        } catch (Exception exception) {
            sendError(connection.session, "Invalid JSON");
            return;
        }

        if (root == null || !root.isObject()) {
            sendError(connection.session, "Invalid message format");
            return;
        }

        JsonNode typeNode = root.get("type");

        if (typeNode == null || !typeNode.isString()) {
            sendError(connection.session, "Message type is missing");
            return;
        }

        String type = typeNode.asText();

        if ("sync".equals(type)) {
            List<Message> pendingMessages =
                    messageService.synchronizeMessages(connection.userId);

            sendEnvelope(
                    connection.session,
                    "syncResult",
                    pendingMessages
            );
            return;
        }

        if (!"send".equals(type)) {
            sendError(connection.session, "Unsupported message type");
            return;
        }
        JsonNode payload = root.get("payload");

        if (payload == null || payload.isNull()) {
            sendError(connection.session, "Message payload is missing");
            return;
        }

        SendRequest request;

        try {
            request = objectMapper.readValue(
                    payload.toString(),
                    SendRequest.class
            );
        } catch (Exception exception) {
            sendError(connection.session, "Invalid message payload");
            return;
        }

        processMessage(connection, request);
    }

    // 3. Validate and save the message.
    private void processMessage(
            ClientConnection connection,
            SendRequest request) throws IOException {

        if (!isValidRequest(request)) {
            sendError(connection.session, "Invalid message information");
            return;
        }

        // Prevent sender identity mismatch.
        if (!connection.userId.equals(request.getSenderId())) {
            sendError(connection.session,
                    "Sender ID does not match connected user");
            return;
        }

        messagesReceived.incrementAndGet();

        try {
            // Use the existing team service.
            // It saves messages and checks for duplicates.
            Acknowledgment acknowledgment =
                    messageService.sendMessage(request);

            // Confirm the server's response to the sender.
            sendEnvelope(
                    connection.session,
                    "ack",
                    acknowledgment
            );

            if (!acknowledgment.isSuccess()) {
                return;
            }

            // Do not process an already accepted retry as a new message.
            if (!"Message stored successfully in SQLite".equals(
                    acknowledgment.getDescription())) {
                return;
            }

            // Retrieve the actual stored message.
            Message storedMessage =
                    messageService.getMessage(request.getMessageId());

            if (storedMessage == null) {
                logger.error("Stored message could not be retrieved");
                return;
            }

            // Deliver to the intended recipient.
            deliverToUser(storedMessage);

        } catch (RuntimeException exception) {

            logger.error("Message processing failed", exception);

            sendError(
                    connection.session,
                    "Message could not be processed"
            );
        }
    }

    // 4. Validate message fields.
    private boolean isValidRequest(SendRequest request) {

        if (request == null
                || request.getMessageId() == null
                || request.getSenderId() == null
                || request.getReceiverId() == null
                || request.getContent() == null) {
            return false;
        }

        return !request.getMessageId().isBlank()
                && request.getMessageId().length() <= 100
                && !request.getSenderId().isBlank()
                && request.getSenderId().length() <= 100
                && !request.getReceiverId().isBlank()
                && request.getReceiverId().length() <= 100
                && !request.getContent().isBlank()
                && request.getContent().length() <= 5000
                && request.getTimestamp() > 0;
    }

    // 5. Deliver a message to all active sessions of its recipient.
    private void deliverToUser(Message message) {

        String receiverId = message.getReceiverId();

        Set<String> sessionIds = userConnections.get(receiverId);

        if (sessionIds == null || sessionIds.isEmpty()) {

            logger.info(
                    "Recipient {} is offline. Message remains stored.",
                    receiverId
            );

            return;
        }

        for (String sessionId : sessionIds) {

            ClientConnection recipient =
                    connections.get(sessionId);

            if (recipient == null) {
                continue;
            }

            try {
                if (recipient.session.isOpen()) {

                    sendEnvelope(
                            recipient.session,
                            "message",
                            message
                    );

                    messagesSent.incrementAndGet();

                } else {
                    removeConnection(sessionId);
                }

            } catch (IOException exception) {

                logger.warn(
                        "Could not deliver message to {}",
                        receiverId,
                        exception
                );

                removeConnection(sessionId);
            }
        }
    }

    // 6. Send JSON responses.
    private void sendEnvelope(
            WebSocketSession session,
            String type,
            Object payload) throws IOException {

        Map<String, Object> envelope = Map.of(
                "type", type,
                "payload", payload
        );

        String json =
                objectMapper.writeValueAsString(envelope);

        if (session.isOpen()) {
            session.sendMessage(new TextMessage(json));
        }
    }

    // 7. Send errors.
    private void sendError(
            WebSocketSession session,
            String description) throws IOException {

        if (!session.isOpen()) {
            return;
        }

        Map<String, Object> error = Map.of(
                "type", "error",
                "message", description
        );

        session.sendMessage(
                new TextMessage(
                        objectMapper.writeValueAsString(error)
                )
        );
    }

    // 8. Identify the user.
    private String extractUserId(WebSocketSession session) {

        // Prefer an authenticated user when available.
        Principal principal = session.getPrincipal();

        if (principal != null
                && principal.getName() != null
                && !principal.getName().isBlank()) {

            return principal.getName();
        }

        // Temporary development method using userId in the URL.
        URI uri = session.getUri();

        if (uri == null || uri.getRawQuery() == null) {
            return null;
        }

        try {
            for (String parameter : uri.getRawQuery().split("&")) {

                String[] parts = parameter.split("=", 2);

                if (parts.length == 2
                        && "userId".equals(parts[0])) {

                    return URLDecoder.decode(
                            parts[1],
                            StandardCharsets.UTF_8
                    );
                }
            }

        } catch (IllegalArgumentException exception) {
            logger.warn("Invalid user ID encoding");
        }

        return null;
    }

    // 9. Remove a disconnected connection.
    private void removeConnection(String sessionId) {

        ClientConnection removed =
                connections.remove(sessionId);

        if (removed == null) {
            return;
        }

        Set<String> sessionIds =
                userConnections.get(removed.userId);

        if (sessionIds != null) {

            sessionIds.remove(sessionId);

            if (sessionIds.isEmpty()) {
                userConnections.remove(
                        removed.userId,
                        sessionIds
                );
            }
        }
    }

    // 10. Handle disconnections.
    @Override
    public void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status) {

        removeConnection(session.getId());

        logger.info("Client disconnected: {}", session.getId());
        logger.info("Active connections: {}", connections.size());
    }

    // 11. Handle connection errors.
    @Override
    public void handleTransportError(
            WebSocketSession session,
            Throwable exception) {

        removeConnection(session.getId());

        logger.error(
                "WebSocket transport error: {}",
                session.getId(),
                exception
        );

        try {
            if (session.isOpen()) {
                session.close(CloseStatus.SERVER_ERROR);
            }
        } catch (IOException closeException) {
            logger.warn("Could not close failed connection");
        }
    }

    // 12. Server statistics.
    public int getActiveConnections() {
        return connections.size();
    }

    public long getMessagesReceived() {
        return messagesReceived.get();
    }

    public long getMessagesSent() {
        return messagesSent.get();
    }

    public double getAverageMessagesSentPerSecond() {

        long elapsedNanos = Math.max(
                1,
                System.nanoTime() - serverStartedAt
        );

        return messagesSent.get()
                / (elapsedNanos / 1_000_000_000.0);
    }

    // Stores each user's connection information.
    private static class ClientConnection {

        private final String userId;
        private final WebSocketSession session;

        private ClientConnection(
                String userId,
                WebSocketSession session) {

            this.userId = userId;
            this.session = session;
        }
    }
}
