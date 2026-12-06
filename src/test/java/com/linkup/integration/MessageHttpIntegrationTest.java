package com.linkup.integration;

import org.springframework.test.annotation.DirtiesContext;
import com.linkup.model.SendRequest;
import com.linkup.model.DeliveryRequest;
import com.linkup.model.Acknowledgment;
import com.linkup.model.Message;
import com.linkup.model.MessageStatus;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
	    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
	)
	@DirtiesContext(
	    classMode = DirtiesContext.ClassMode.AFTER_CLASS
	)
	class MessageHttpIntegrationTest {


    @LocalServerPort
    private int port;

    @TempDir
    static Path tempDir;

    private HttpClient client;

    private ObjectMapper mapper;

    @DynamicPropertySource
    static void databaseProperties(
            DynamicPropertyRegistry registry) {

        registry.add(
                "spring.datasource.url",
                () -> "jdbc:sqlite:"
                    + tempDir.resolve("http-test.db")
                             .toAbsolutePath()
        );
    }

    @BeforeEach
    void setUp() {

        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();

        mapper = new ObjectMapper();
    }

    private String baseUrl() {

        return "http://localhost:" + port
                + "/api/messages";
    }

    private SendRequest createMessage(String receiver) {

        return new SendRequest(
                UUID.randomUUID().toString(),
                "Dana",
                receiver,
                "HTTP integration test message",
                System.currentTimeMillis()
        );
    }

    private HttpResponse<String> post(
            String endpoint, Object body)
            throws Exception {

        String json = mapper.writeValueAsString(body);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + endpoint))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    private HttpResponse<String> get(String endpoint)
            throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + endpoint))
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build();

        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    // Test 1: Successful HTTP message transmission

    @Test
    void testSuccessfulTransmission() throws Exception {

        SendRequest message = createMessage("Ahmed");

        HttpResponse<String> response =
                post("/send", message);

        assertEquals(200, response.statusCode());

        Acknowledgment ack = mapper.readValue(
                response.body(),
                Acknowledgment.class
        );

        assertTrue(ack.isSuccess());

        assertEquals(
                message.getMessageId(),
                ack.getMessageId()
        );

        assertEquals(
                MessageStatus.SENT,
                ack.getStatus()
        );
    }

    // Test 2: Invalid message validation

    @Test
    void testInvalidMessage() throws Exception {

        SendRequest message = createMessage("Ahmed");

        message.setContent("");

        HttpResponse<String> response =
                post("/send", message);

        assertEquals(400, response.statusCode());
    }

    // Test 3: Retrieve a message through HTTP

    @Test
    void testRetrieveMessage() throws Exception {

        SendRequest message = createMessage("Ahmed");

        assertEquals(
                200,
                post("/send", message).statusCode()
        );

        HttpResponse<String> response =
                get("/" + message.getMessageId());

        assertEquals(200, response.statusCode());

        Message result = mapper.readValue(
                response.body(),
                Message.class
        );

        assertEquals(
                message.getContent(),
                result.getContent()
        );

        assertEquals("Ahmed", result.getReceiverId());
    }

    // Test 4: Retrieve nonexistent message

    @Test
    void testNonexistentMessage() throws Exception {

        HttpResponse<String> response =
                get("/" + UUID.randomUUID());

        assertEquals(404, response.statusCode());
    }

    // Test 5: Duplicate message transmission

    @Test
    void testDuplicateTransmission() throws Exception {

        SendRequest message = createMessage("Ahmed");

        assertEquals(
                200,
                post("/send", message).statusCode()
        );

        HttpResponse<String> secondResponse =
                post("/send", message);

        assertEquals(
                200,
                secondResponse.statusCode()
        );

        Acknowledgment ack = mapper.readValue(
                secondResponse.body(),
                Acknowledgment.class
        );

        assertTrue(ack.isSuccess());

        assertEquals(
                "Message already accepted",
                ack.getDescription()
        );

        Message[] messages = mapper.readValue(
                get("").body(),
                Message[].class
        );

        long count = Arrays.stream(messages)
                .filter(m -> m.getMessageId().equals(
                        message.getMessageId()
                ))
                .count();

        assertEquals(1, count);
    }

    // Test 6: Conflicting message ID

    @Test
    void testMessageIdConflict() throws Exception {

        SendRequest message = createMessage("Ahmed");

        assertEquals(
                200,
                post("/send", message).statusCode()
        );

        message.setContent("Conflicting content");

        HttpResponse<String> response =
                post("/send", message);

        assertEquals(409, response.statusCode());
    }

    // Test 7: Successful delivery acknowledgment

    @Test
    void testDeliveryAcknowledgment() throws Exception {

        SendRequest message = createMessage("Ahmed");

        assertEquals(
                200,
                post("/send", message).statusCode()
        );

        DeliveryRequest deliveryRequest =
                new DeliveryRequest(
                        message.getMessageId(),
                        "Ahmed"
                );

        HttpResponse<String> response =
                post("/ack", deliveryRequest);

        assertEquals(200, response.statusCode());

        Acknowledgment ack = mapper.readValue(
                response.body(),
                Acknowledgment.class
        );

        assertTrue(ack.isSuccess());

        assertEquals(
                MessageStatus.DELIVERED,
                ack.getStatus()
        );

        Message stored = mapper.readValue(
                get("/" + message.getMessageId()).body(),
                Message.class
        );

        assertEquals(
                MessageStatus.DELIVERED,
                stored.getStatus()
        );
    }

    // Test 8: Incorrect recipient acknowledgment

    @Test
    void testIncorrectRecipient() throws Exception {

        SendRequest message = createMessage("Ahmed");

        assertEquals(
                200,
                post("/send", message).statusCode()
        );

        DeliveryRequest deliveryRequest =
                new DeliveryRequest(
                        message.getMessageId(),
                        "Omar"
                );

        HttpResponse<String> response =
                post("/ack", deliveryRequest);

        assertEquals(403, response.statusCode());
    }

    // Test 9: Repeated delivery acknowledgment

    @Test
    void testRepeatedAcknowledgment() throws Exception {

        SendRequest message = createMessage("Ahmed");

        assertEquals(
                200,
                post("/send", message).statusCode()
        );

        DeliveryRequest deliveryRequest =
                new DeliveryRequest(
                        message.getMessageId(),
                        "Ahmed"
                );

        assertEquals(
                200,
                post("/ack", deliveryRequest).statusCode()
        );

        HttpResponse<String> response =
                post("/ack", deliveryRequest);

        assertEquals(200, response.statusCode());

        Acknowledgment ack = mapper.readValue(
                response.body(),
                Acknowledgment.class
        );

        assertTrue(ack.isSuccess());

        assertEquals(
                "Delivery already acknowledged",
                ack.getDescription()
        );
    }

    // Test 10: Offline message synchronization

    @Test
    void testOfflineSynchronization() throws Exception {

        String receiver = "User_" + UUID.randomUUID();

        SendRequest message = createMessage(receiver);

        assertEquals(
                200,
                post("/send", message).statusCode()
        );

        HttpResponse<String> response =
                get("/sync/" + receiver);

        assertEquals(200, response.statusCode());

        Message[] messages = mapper.readValue(
                response.body(),
                Message[].class
        );

        assertEquals(1, messages.length);

        assertEquals(
                message.getMessageId(),
                messages[0].getMessageId()
        );
    }

    // Test 11: Delivered messages excluded from sync

    @Test
    void testDeliveredMessageExcluded()
            throws Exception {

        String receiver = "User_" + UUID.randomUUID();

        SendRequest message = createMessage(receiver);

        assertEquals(
                200,
                post("/send", message).statusCode()
        );

        DeliveryRequest deliveryRequest =
                new DeliveryRequest(
                        message.getMessageId(),
                        receiver
                );

        assertEquals(
                200,
                post("/ack", deliveryRequest).statusCode()
        );

        HttpResponse<String> response =
                get("/sync/" + receiver);

        assertEquals(200, response.statusCode());

        Message[] messages = mapper.readValue(
                response.body(),
                Message[].class
        );

        assertEquals(0, messages.length);
    }

    // Test 12: Recipient isolation during synchronization

    @Test
    void testRecipientIsolation() throws Exception {

        String receiverA = "User_" + UUID.randomUUID();

        String receiverB = "User_" + UUID.randomUUID();

        SendRequest first = createMessage(receiverA);

        SendRequest second = createMessage(receiverB);

        assertEquals(
                200,
                post("/send", first).statusCode()
        );

        assertEquals(
                200,
                post("/send", second).statusCode()
        );

        Message[] messages = mapper.readValue(
                get("/sync/" + receiverA).body(),
                Message[].class
        );

        assertEquals(1, messages.length);

        assertEquals(
                receiverA,
                messages[0].getReceiverId()
        );

        assertEquals(
                first.getMessageId(),
                messages[0].getMessageId()
        );
    }
}