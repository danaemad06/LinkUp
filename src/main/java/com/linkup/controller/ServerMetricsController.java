
package com.linkup.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.linkup.websocket.LinkUpWebSocketHandler;

@RestController
@RequestMapping("/api/metrics")
public class ServerMetricsController {

    private final LinkUpWebSocketHandler webSocketHandler;

    public ServerMetricsController(
            LinkUpWebSocketHandler webSocketHandler) {

        this.webSocketHandler = webSocketHandler;
    }

    @GetMapping
    public Map<String, Object> getMetrics() {

        return Map.of(
            "activeConnections",
            webSocketHandler.getActiveConnections(),

            "messagesReceived",
            webSocketHandler.getMessagesReceived(),

            "messagesSent",
            webSocketHandler.getMessagesSent(),

            "averageMessagesSentPerSecond",
            webSocketHandler.getAverageMessagesSentPerSecond()
        );
    }
}



