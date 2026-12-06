package com.linkup.client;

import com.linkup.model.SendRequest;
import com.linkup.model.FailedMessage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FailedMessageRepositoryTest {

    private String userId;

    private ClientDatabase database;

    private OutgoingMessageRepository outgoingRepository;

    private FailedMessageRepository failedRepository;

    private SendRequest message;

    @BeforeEach
    void setUp() {

        userId = "Test_" + UUID.randomUUID();

        database = new ClientDatabase(userId);

        outgoingRepository =
                new OutgoingMessageRepository(database);

        failedRepository =
                new FailedMessageRepository(database);

        message = new SendRequest(
                UUID.randomUUID().toString(),
                userId,
                "Ahmed",
                "Testing permanent rejection",
                System.currentTimeMillis()
        );
    }

    @AfterEach
    void cleanUp() throws Exception {

        Files.deleteIfExists(
                Path.of("client_" + userId + ".db-journal")
        );

        Files.deleteIfExists(
                Path.of("client_" + userId + ".db-wal")
        );

        Files.deleteIfExists(
                Path.of("client_" + userId + ".db-shm")
        );

        Files.deleteIfExists(
                Path.of("client_" + userId + ".db")
        );
    }

    // TEST 1: Failed storage initially empty

    @Test
    void testInitiallyEmptyFailedStorage() {

        assertEquals(
                0,
                failedRepository.countMessages()
        );

        assertTrue(
                failedRepository.findAll().isEmpty()
        );
    }

    // TEST 2: Archive a permanently rejected message

    @Test
    void testArchiveFailedMessage() {

        outgoingRepository.saveMessage(message);

        failedRepository.moveToFailed(
                message,
                "PERMANENT_REJECTION:409"
        );

        assertEquals(
                1,
                failedRepository.countMessages()
        );
    }

    // TEST 3: Remove archived message from outgoing queue

    @Test
    void testRemoveFailedMessageFromOutgoingQueue() {

        outgoingRepository.saveMessage(message);

        assertTrue(
                outgoingRepository.containsMessage(
                        message.getMessageId()
                )
        );

        failedRepository.moveToFailed(
                message,
                "PERMANENT_REJECTION:409"
        );

        assertFalse(
                outgoingRepository.containsMessage(
                        message.getMessageId()
                )
        );

        assertEquals(
                0,
                outgoingRepository.countMessages()
        );
    }

    // TEST 4: Preserve all original message information

    @Test
    void testPreserveOriginalMessageInformation() {

        outgoingRepository.saveMessage(message);

        failedRepository.moveToFailed(
                message,
                "PERMANENT_REJECTION:409"
        );

        FailedMessage stored =
                failedRepository.findAll().get(0);

        assertEquals(
                message.getMessageId(),
                stored.getMessageId()
        );

        assertEquals(
                message.getSenderId(),
                stored.getSenderId()
        );

        assertEquals(
                message.getReceiverId(),
                stored.getReceiverId()
        );

        assertEquals(
                message.getContent(),
                stored.getContent()
        );

        assertEquals(
                message.getTimestamp(),
                stored.getTimestamp()
        );

        assertEquals(
                "PERMANENT_REJECTION:409",
                stored.getFailureReason()
        );

        assertTrue(stored.getFailedAt() > 0);
    }

    // TEST 5: Preserve HTTP 400 failure reason

    @Test
    void testPreserveInvalidMessageFailureReason() {

        outgoingRepository.saveMessage(message);

        failedRepository.moveToFailed(
                message,
                "PERMANENT_REJECTION:400"
        );

        FailedMessage stored =
                failedRepository.findAll().get(0);

        assertEquals(
                "PERMANENT_REJECTION:400",
                stored.getFailureReason()
        );
    }

    // TEST 6: Failed message survives database reopening

    @Test
    void testFailedMessagePersistence() {

        outgoingRepository.saveMessage(message);

        failedRepository.moveToFailed(
                message,
                "PERMANENT_REJECTION:409"
        );

        ClientDatabase reopenedDatabase =
                new ClientDatabase(userId);

        FailedMessageRepository reopenedRepository =
                new FailedMessageRepository(
                        reopenedDatabase
                );

        assertEquals(
                1,
                reopenedRepository.countMessages()
        );

        FailedMessage stored =
                reopenedRepository.findAll().get(0);

        assertEquals(
                message.getMessageId(),
                stored.getMessageId()
        );

        assertEquals(
                message.getContent(),
                stored.getContent()
        );

        assertEquals(
                "PERMANENT_REJECTION:409",
                stored.getFailureReason()
        );
    }

    // TEST 7: Transaction rollback when outgoing message
    // does not exist

    @Test
    void testRollbackWhenOutgoingMessageDoesNotExist() {

        assertThrows(
                IllegalStateException.class,
                () -> failedRepository.moveToFailed(
                        message,
                        "PERMANENT_REJECTION:409"
                )
        );

        assertEquals(
                0,
                failedRepository.countMessages()
        );

        assertEquals(
                0,
                outgoingRepository.countMessages()
        );
    }

    // TEST 8: Archiving one message does not affect others

    @Test
    void testOtherOutgoingMessagesRemainUnaffected() {

        SendRequest secondMessage = new SendRequest(
                UUID.randomUUID().toString(),
                userId,
                "Omar",
                "Another pending message",
                System.currentTimeMillis()
        );

        outgoingRepository.saveMessage(message);

        outgoingRepository.saveMessage(secondMessage);

        failedRepository.moveToFailed(
                message,
                "PERMANENT_REJECTION:409"
        );

        assertEquals(
                1,
                failedRepository.countMessages()
        );

        assertEquals(
                1,
                outgoingRepository.countMessages()
        );

        assertTrue(
                outgoingRepository.containsMessage(
                        secondMessage.getMessageId()
                )
        );

        assertFalse(
                outgoingRepository.containsMessage(
                        message.getMessageId()
                )
        );

        List<FailedMessage> failedMessages =
                failedRepository.findAll();

        assertEquals(
                message.getMessageId(),
                failedMessages.get(0).getMessageId()
        );
    }
}