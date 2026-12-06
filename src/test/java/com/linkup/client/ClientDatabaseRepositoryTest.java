package com.linkup.client;

import com.linkup.model.Message;
import com.linkup.model.MessageStatus;
import com.linkup.model.SendRequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ClientDatabaseRepositoryTest {

    private String userId;

    private ClientDatabase database;

    private ReceivedMessageRepository receivedRepository;

    private OutgoingMessageRepository outgoingRepository;

    private Message receivedMessage;

    private SendRequest outgoingMessage;

    @BeforeEach
    void setUp() {

        userId = "Test_" + UUID.randomUUID();

        database = new ClientDatabase(userId);

        receivedRepository =
                new ReceivedMessageRepository(database);

        outgoingRepository =
                new OutgoingMessageRepository(database);

        receivedMessage = new Message(
                "received-001",
                "Dana",
                userId,
                "Testing received messages",
                1796570000000L,
                MessageStatus.SENT
        );

        outgoingMessage = new SendRequest(
                "outgoing-001",
                userId,
                "Ahmed",
                "Testing outgoing messages",
                1796570000000L
        );
    }

    @AfterEach
    void cleanUp() throws Exception {

        Files.deleteIfExists(
                Path.of("client_" + userId + ".db")
        );

        Files.deleteIfExists(
                Path.of("client_" + userId + ".db-journal")
        );

        Files.deleteIfExists(
                Path.of("client_" + userId + ".db-wal")
        );

        Files.deleteIfExists(
                Path.of("client_" + userId + ".db-shm")
        );
    }

    // Test 1: Store received message

    @Test
    void testSaveReceivedMessage() {

        assertTrue(
                receivedRepository.saveMessage(receivedMessage)
        );

        assertEquals(
                1,
                receivedRepository.countMessages()
        );
    }

    // Test 2: Prevent duplicate received messages

    @Test
    void testReceivedDuplicatePrevention() {

        assertTrue(
                receivedRepository.saveMessage(receivedMessage)
        );

        assertFalse(
                receivedRepository.saveMessage(receivedMessage)
        );

        assertEquals(
                1,
                receivedRepository.countMessages()
        );
    }

    // Test 3: Retrieve received message

    @Test
    void testRetrieveReceivedMessage() {

        receivedRepository.saveMessage(receivedMessage);

        Message result =
                receivedRepository.findById("received-001");

        assertNotNull(result);

        assertEquals("Dana", result.getSenderId());

        assertEquals(userId, result.getReceiverId());

        assertEquals(
                "Testing received messages",
                result.getContent()
        );

        assertEquals(
                1796570000000L,
                result.getTimestamp()
        );
    }

    // Test 4: Received message persistence

    @Test
    void testReceivedMessagePersistence() {

        receivedRepository.saveMessage(receivedMessage);

        ClientDatabase reopenedDatabase =
                new ClientDatabase(userId);

        ReceivedMessageRepository reopenedRepository =
                new ReceivedMessageRepository(
                        reopenedDatabase
                );

        assertTrue(
                reopenedRepository.containsMessage(
                        "received-001"
                )
        );

        assertEquals(
                1,
                reopenedRepository.countMessages()
        );
    }

    // Test 5: Duplicate prevention after reopening database

    @Test
    void testPersistentDuplicatePrevention() {

        receivedRepository.saveMessage(receivedMessage);

        ClientDatabase reopenedDatabase =
                new ClientDatabase(userId);

        ReceivedMessageRepository reopenedRepository =
                new ReceivedMessageRepository(
                        reopenedDatabase
                );

        assertFalse(
                reopenedRepository.saveMessage(
                        receivedMessage
                )
        );

        assertEquals(
                1,
                reopenedRepository.countMessages()
        );
    }

    // Test 6: Save outgoing message

    @Test
    void testSaveOutgoingMessage() {

        assertTrue(
                outgoingRepository.saveMessage(outgoingMessage)
        );

        assertEquals(
                1,
                outgoingRepository.countMessages()
        );

        assertTrue(
                outgoingRepository.containsMessage(
                        "outgoing-001"
                )
        );
    }

    // Test 7: Prevent duplicate outgoing messages

    @Test
    void testOutgoingDuplicatePrevention() {

        assertTrue(
                outgoingRepository.saveMessage(outgoingMessage)
        );

        assertFalse(
                outgoingRepository.saveMessage(outgoingMessage)
        );

        assertEquals(
                1,
                outgoingRepository.countMessages()
        );
    }

    // Test 8: Recover pending outgoing messages

    @Test
    void testOutgoingMessageRecovery() {

        outgoingRepository.saveMessage(outgoingMessage);

        ClientDatabase reopenedDatabase =
                new ClientDatabase(userId);

        OutgoingMessageRepository reopenedRepository =
                new OutgoingMessageRepository(
                        reopenedDatabase
                );

        List<SendRequest> pending =
                reopenedRepository.findAll();

        assertEquals(1, pending.size());

        SendRequest recovered = pending.get(0);

        assertEquals(
                "outgoing-001",
                recovered.getMessageId()
        );

        assertEquals(
                userId,
                recovered.getSenderId()
        );

        assertEquals(
                "Ahmed",
                recovered.getReceiverId()
        );

        assertEquals(
                "Testing outgoing messages",
                recovered.getContent()
        );

        assertEquals(
                1796570000000L,
                recovered.getTimestamp()
        );
    }

    // Test 9: Remove acknowledged outgoing message

    @Test
    void testRemoveOutgoingMessage() {

        outgoingRepository.saveMessage(outgoingMessage);

        assertTrue(
                outgoingRepository.deleteMessage(
                        "outgoing-001"
                )
        );

        assertFalse(
                outgoingRepository.containsMessage(
                        "outgoing-001"
                )
        );

        assertEquals(
                0,
                outgoingRepository.countMessages()
        );
    }

    // Test 10: Chronological outgoing message ordering

    @Test
    void testOutgoingMessageOrdering() {

        SendRequest laterMessage = new SendRequest(
                "outgoing-002",
                userId,
                "Ahmed",
                "Later outgoing message",
                1796570005000L
        );

        outgoingRepository.saveMessage(laterMessage);

        outgoingRepository.saveMessage(outgoingMessage);

        List<SendRequest> pending =
                outgoingRepository.findAll();

        assertEquals(2, pending.size());

        assertEquals(
                "outgoing-001",
                pending.get(0).getMessageId()
        );

        assertEquals(
                "outgoing-002",
                pending.get(1).getMessageId()
        );
    }

    // Test 11: Empty outgoing queue

    @Test
    void testEmptyOutgoingQueue() {

        assertEquals(
                0,
                outgoingRepository.countMessages()
        );

        assertTrue(
                outgoingRepository.findAll().isEmpty()
        );
    }

    // Test 12: Received and outgoing storage independence

    @Test
    void testStorageIndependence() {

        receivedRepository.saveMessage(receivedMessage);

        outgoingRepository.saveMessage(outgoingMessage);

        outgoingRepository.deleteMessage("outgoing-001");

        assertEquals(
                1,
                receivedRepository.countMessages()
        );

        assertEquals(
                0,
                outgoingRepository.countMessages()
        );

        assertTrue(
                receivedRepository.containsMessage(
                        "received-001"
                )
        );
    }
}