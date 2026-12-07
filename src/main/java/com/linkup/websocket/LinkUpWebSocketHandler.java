
package com.linkup.websocket;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class LinkUpWebSocketHandler extends TextWebSocketHandler {

    private static final Logger logger =
            LoggerFactory.getLogger(LinkUpWebSocketHandler.class);

    private final Map<String, WebSocketSession> sessions =
            new ConcurrentHashMap<>();
    private final java.util.concurrent.atomic.AtomicLong messagesReceived =
        new java.util.concurrent.atomic.AtomicLong(0);

private final java.util.concurrent.atomic.AtomicLong messagesSent =
        new java.util.concurrent.atomic.AtomicLong(0);

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.put(session.getId(), session);

        logger.info("Client connected: {}", session.getId());
        logger.info("Active connections: {}", sessions.size());
    }

    @Override
    protected void handleTextMessage(
            WebSocketSession session, TextMessage message) {
        messagesReceived.incrementAndGet();

        logger.info("Message received from {}: {}",
                session.getId(), message.getPayload());
    }

    @Override
    public void afterConnectionClosed(
            WebSocketSession session, CloseStatus status) {

        sessions.remove(session.getId());

        logger.info("Client disconnected: {}", session.getId());
        logger.info("Active connections: {}", sessions.size());
    }

    @Override
    public void handleTransportError(
            WebSocketSession session, Throwable exception) {

        sessions.remove(session.getId());

        logger.error("Connection error: {}", session.getId(),
                exception);
    }

        public long getMessagesReceived() {
    return messagesReceived.get();
}

public long getMessagesSent() {
    return messagesSent.get();
}
    public void recordMessageSent() {
    messagesSent.incrementAndGet();
}
    

    public int getActiveConnections() {
        return sessions.size();
    }
}
