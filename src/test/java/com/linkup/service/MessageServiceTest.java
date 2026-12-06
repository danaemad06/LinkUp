package com.linkup.service;

import com.linkup.model.SendRequest;
import com.linkup.model.Message;
import com.linkup.model.MessageStatus;
import com.linkup.model.Acknowledgment;
import com.linkup.model.DeliveryRequest;
import com.linkup.repository.MessageRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MessageServiceTest {

    private MessageRepository repository;

    private MessageService service;

    private SendRequest request;

    private Message storedMessage;

    @BeforeEach
    void setUp() {

        repository = mock(MessageRepository.class);

        service = new MessageService(repository);

        request = new SendRequest(
                "test-001",
                "Dana",
                "Ahmed",
                "Hello Ahmed",
                1796570000000L
        );

        storedMessage = new Message(
                "test-001",
                "Dana",
                "Ahmed",
                "Hello Ahmed",
                1796570000000L,
                MessageStatus.SENT
        );
    }

    // Test 1: Successful message transmission

    @Test
    void testSuccessfulMessageTransmission() {

        when(repository.saveMessage(any(Message.class)))
                .thenReturn(true);

        Acknowledgment acknowledgment =
                service.sendMessage(request);

        assertTrue(acknowledgment.isSuccess());

        assertEquals(
                "test-001",
                acknowledgment.getMessageId()
        );

        assertEquals(
                MessageStatus.SENT,
                acknowledgment.getStatus()
        );

        verify(repository, times(1))
                .saveMessage(any(Message.class));
    }

    // Test 2: Duplicate message prevention

    @Test
    void testDuplicateMessage() {

        when(repository.saveMessage(any(Message.class)))
                .thenReturn(false);

        when(repository.findById("test-001"))
                .thenReturn(storedMessage);

        Acknowledgment acknowledgment =
                service.sendMessage(request);

        assertTrue(acknowledgment.isSuccess());

        assertEquals(
                "Message already accepted",
                acknowledgment.getDescription()
        );

        assertEquals(
                MessageStatus.SENT,
                acknowledgment.getStatus()
        );
    }

    // Test 3: Conflicting message ID

    @Test
    void testMessageIdConflict() {

        when(repository.saveMessage(any(Message.class)))
                .thenReturn(false);

        when(repository.findById("test-001"))
                .thenReturn(storedMessage);

        request.setContent("Different message content");

        Acknowledgment acknowledgment =
                service.sendMessage(request);

        assertFalse(acknowledgment.isSuccess());

        assertEquals(
                "Message ID conflict",
                acknowledgment.getDescription()
        );
    }

    // Test 4: Retrieve existing message

    @Test
    void testRetrieveExistingMessage() {

        when(repository.findById("test-001"))
                .thenReturn(storedMessage);

        Message result =
                service.getMessage("test-001");

        assertNotNull(result);

        assertEquals(
                "Hello Ahmed",
                result.getContent()
        );

        assertEquals(
                "Ahmed",
                result.getReceiverId()
        );
    }

    // Test 5: Retrieve nonexistent message

    @Test
    void testRetrieveNonexistentMessage() {

        when(repository.findById("unknown"))
                .thenReturn(null);

        Message result =
                service.getMessage("unknown");

        assertNull(result);
    }

    // Test 6: Successful delivery acknowledgment

    @Test
    void testSuccessfulDeliveryAcknowledgment() {

        Message deliveredMessage = new Message(
                "test-001",
                "Dana",
                "Ahmed",
                "Hello Ahmed",
                1796570000000L,
                MessageStatus.DELIVERED
        );

        when(repository.findById("test-001"))
                .thenReturn(storedMessage, deliveredMessage);

        when(repository.markDelivered("test-001", "Ahmed"))
                .thenReturn(true);

        DeliveryRequest deliveryRequest =
                new DeliveryRequest("test-001", "Ahmed");

        Acknowledgment acknowledgment =
                service.acknowledgeDelivery(deliveryRequest);

        assertTrue(acknowledgment.isSuccess());

        assertEquals(
                MessageStatus.DELIVERED,
                acknowledgment.getStatus()
        );
    }

    // Test 7: Incorrect recipient acknowledgment

    @Test
    void testIncorrectRecipientAcknowledgment() {

        when(repository.findById("test-001"))
                .thenReturn(storedMessage);

        DeliveryRequest deliveryRequest =
                new DeliveryRequest("test-001", "Omar");

        Acknowledgment acknowledgment =
                service.acknowledgeDelivery(deliveryRequest);

        assertFalse(acknowledgment.isSuccess());

        assertEquals(
                "Invalid receiver",
                acknowledgment.getDescription()
        );

        verify(repository, never())
                .markDelivered(anyString(), anyString());
    }

    // Test 8: Acknowledge nonexistent message

    @Test
    void testAcknowledgeNonexistentMessage() {

        when(repository.findById("unknown"))
                .thenReturn(null);

        DeliveryRequest deliveryRequest =
                new DeliveryRequest("unknown", "Ahmed");

        Acknowledgment acknowledgment =
                service.acknowledgeDelivery(deliveryRequest);

        assertFalse(acknowledgment.isSuccess());

        assertEquals(
                "Message not found",
                acknowledgment.getDescription()
        );
    }

    // Test 9: Repeated delivery acknowledgment

    @Test
    void testRepeatedDeliveryAcknowledgment() {

        storedMessage.setStatus(MessageStatus.DELIVERED);

        when(repository.findById("test-001"))
                .thenReturn(storedMessage);

        when(repository.markDelivered("test-001", "Ahmed"))
                .thenReturn(false);

        DeliveryRequest deliveryRequest =
                new DeliveryRequest("test-001", "Ahmed");

        Acknowledgment acknowledgment =
                service.acknowledgeDelivery(deliveryRequest);

        assertTrue(acknowledgment.isSuccess());

        assertEquals(
                MessageStatus.DELIVERED,
                acknowledgment.getStatus()
        );

        assertEquals(
                "Delivery already acknowledged",
                acknowledgment.getDescription()
        );
    }

    // Test 10: Offline message synchronization

    @Test
    void testOfflineSynchronization() {

        when(repository.findUndeliveredMessages("Ahmed"))
                .thenReturn(List.of(storedMessage));

        List<Message> messages =
                service.synchronizeMessages("Ahmed");

        assertEquals(1, messages.size());

        assertEquals(
                "test-001",
                messages.get(0).getMessageId()
        );

        assertEquals(
                "Ahmed",
                messages.get(0).getReceiverId()
        );
    }

    // Test 11: No pending offline messages

    @Test
    void testEmptyOfflineSynchronization() {

        when(repository.findUndeliveredMessages("Ahmed"))
                .thenReturn(List.of());

        List<Message> messages =
                service.synchronizeMessages("Ahmed");

        assertTrue(messages.isEmpty());
    }
}