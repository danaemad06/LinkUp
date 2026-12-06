package com.linkup.repository;

import com.linkup.model.Message;
import com.linkup.model.MessageStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ClassPathResource;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MessageRepositoryTest {

    @TempDir
    Path tempDir;

    private MessageRepository repository;

    private JdbcTemplate jdbcTemplate;

    private Message message;

    @BeforeEach
    void setUp() {

        String databaseUrl =
                "jdbc:sqlite:"
                + tempDir.resolve("test.db").toAbsolutePath();

        DriverManagerDataSource dataSource =
                new DriverManagerDataSource();

        dataSource.setDriverClassName("org.sqlite.JDBC");

        dataSource.setUrl(databaseUrl);

        jdbcTemplate = new JdbcTemplate(dataSource);

        ResourceDatabasePopulator populator =
                new ResourceDatabasePopulator(
                        new ClassPathResource("schema.sql")
                );

        populator.execute(dataSource);

        repository = new MessageRepository(jdbcTemplate);

        message = new Message(
                "test-001",
                "Dana",
                "Ahmed",
                "Database testing message",
                1796570000000L,
                MessageStatus.SENT
        );
    }

    // Test 1: Save a message

    @Test
    void testSaveMessage() {

        assertTrue(repository.saveMessage(message));

        assertEquals(1, repository.findAll().size());
    }

    // Test 2: Retrieve a saved message

    @Test
    void testFindMessageById() {

        repository.saveMessage(message);

        Message result =
                repository.findById("test-001");

        assertNotNull(result);

        assertEquals("Dana", result.getSenderId());

        assertEquals("Ahmed", result.getReceiverId());

        assertEquals(
                "Database testing message",
                result.getContent()
        );

        assertEquals(
                1796570000000L,
                result.getTimestamp()
        );

        assertEquals(
                MessageStatus.SENT,
                result.getStatus()
        );
    }

    // Test 3: Prevent duplicate messages

    @Test
    void testDuplicatePrevention() {

        assertTrue(repository.saveMessage(message));

        assertFalse(repository.saveMessage(message));

        assertEquals(1, repository.findAll().size());
    }

    // Test 4: Protect original message content

    @Test
    void testConflictingMessageId() {

        repository.saveMessage(message);

        Message conflictingMessage = new Message(
                "test-001",
                "Dana",
                "Ahmed",
                "Different content",
                1796570000000L,
                MessageStatus.SENT
        );

        assertFalse(
                repository.saveMessage(conflictingMessage)
        );

        Message original =
                repository.findById("test-001");

        assertEquals(
                "Database testing message",
                original.getContent()
        );

        assertEquals(1, repository.findAll().size());
    }

    // Test 5: Retrieve nonexistent message

    @Test
    void testNonexistentMessage() {

        assertNull(repository.findById("unknown"));
    }

    // Test 6: Retrieve only the correct recipient's messages

    @Test
    void testRecipientFiltering() {

        repository.saveMessage(message);

        Message secondMessage = new Message(
                "test-002",
                "Dana",
                "Omar",
                "Message for Omar",
                1796570001000L,
                MessageStatus.SENT
        );

        repository.saveMessage(secondMessage);

        List<Message> ahmedMessages =
                repository.findUndeliveredMessages("Ahmed");

        List<Message> omarMessages =
                repository.findUndeliveredMessages("Omar");

        assertEquals(1, ahmedMessages.size());

        assertEquals(1, omarMessages.size());

        assertEquals(
                "Ahmed",
                ahmedMessages.get(0).getReceiverId()
        );

        assertEquals(
                "Omar",
                omarMessages.get(0).getReceiverId()
        );
    }

    // Test 7: Update delivery status

    @Test
    void testMarkDelivered() {

        repository.saveMessage(message);

        assertTrue(
                repository.markDelivered(
                        "test-001",
                        "Ahmed"
                )
        );

        Message result =
                repository.findById("test-001");

        assertEquals(
                MessageStatus.DELIVERED,
                result.getStatus()
        );
    }

    // Test 8: Prevent incorrect recipient acknowledgment

    @Test
    void testIncorrectRecipient() {

        repository.saveMessage(message);

        assertFalse(
                repository.markDelivered(
                        "test-001",
                        "Omar"
                )
        );

        assertEquals(
                MessageStatus.SENT,
                repository.findById("test-001").getStatus()
        );
    }

    // Test 9: Exclude delivered messages from synchronization

    @Test
    void testExcludeDeliveredMessages() {

        repository.saveMessage(message);

        assertEquals(
                1,
                repository.findUndeliveredMessages("Ahmed").size()
        );

        repository.markDelivered("test-001", "Ahmed");

        assertTrue(
                repository.findUndeliveredMessages("Ahmed").isEmpty()
        );

        assertEquals(1, repository.findAll().size());
    }

    // Test 10: Repeated delivery acknowledgment

    @Test
    void testRepeatedDeliveryAcknowledgment() {

        repository.saveMessage(message);

        assertTrue(
                repository.markDelivered(
                        "test-001",
                        "Ahmed"
                )
        );

        assertFalse(
                repository.markDelivered(
                        "test-001",
                        "Ahmed"
                )
        );

        assertEquals(
                MessageStatus.DELIVERED,
                repository.findById("test-001").getStatus()
        );
    }

    // Test 11: Chronological message ordering

    @Test
    void testChronologicalOrdering() {

        Message laterMessage = new Message(
                "test-002",
                "Dana",
                "Ahmed",
                "Later message",
                1796570005000L,
                MessageStatus.SENT
        );

        repository.saveMessage(laterMessage);

        repository.saveMessage(message);

        List<Message> messages =
                repository.findUndeliveredMessages("Ahmed");

        assertEquals(2, messages.size());

        assertEquals(
                "test-001",
                messages.get(0).getMessageId()
        );

        assertEquals(
                "test-002",
                messages.get(1).getMessageId()
        );
    }

    // Test 12: Persistence across database connections

    @Test
    void testDatabasePersistence() {

        repository.saveMessage(message);

        DriverManagerDataSource newDataSource =
                new DriverManagerDataSource();

        newDataSource.setDriverClassName("org.sqlite.JDBC");

        newDataSource.setUrl(
                "jdbc:sqlite:"
                + tempDir.resolve("test.db").toAbsolutePath()
        );

        JdbcTemplate newJdbcTemplate =
                new JdbcTemplate(newDataSource);

        MessageRepository newRepository =
                new MessageRepository(newJdbcTemplate);

        Message recovered =
                newRepository.findById("test-001");

        assertNotNull(recovered);

        assertEquals(
                "Database testing message",
                recovered.getContent()
        );

        assertEquals(
                MessageStatus.SENT,
                recovered.getStatus()
        );
    }
}