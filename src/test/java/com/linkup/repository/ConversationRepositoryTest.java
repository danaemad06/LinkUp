package com.linkup.repository;

import com.linkup.model.Message;
import com.linkup.model.MessageStatus;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests that history queries only return messages the user is allowed to see.
 * Uses its own SQLite file under target/ and random user IDs, so it can be re-run.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:sqlite:target/linkup-chat-test.db")
class ConversationRepositoryTest {

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private ConversationRepository conversationRepository;

    private String newUser() {
        return "u_" + UUID.randomUUID().toString().substring(0, 8);
    }

    private void save(String from, String to, String text, long timestamp) {
        messageRepository.saveMessage(new Message(
                UUID.randomUUID().toString(), from, to, text, timestamp, MessageStatus.SENT));
    }

    @Test
    void conversationContainsOnlyTheTwoUsersMessagesInOrder() {
        String a = newUser();
        String b = newUser();
        String c = newUser();
        save(b, a, "second", 2000);
        save(a, b, "first", 1000);
        save(a, c, "private a to c", 1500);
        save(c, b, "private c to b", 1600);

        List<Message> result = conversationRepository.findBetween(a, b);

        assertEquals(2, result.size());
        assertEquals("first", result.get(0).getContent());
        assertEquals("second", result.get(1).getContent());
    }

    @Test
    void userWithNoConversationSeesNothing() {
        String a = newUser();
        String b = newUser();
        String outsider = newUser();
        save(a, b, "hello", 1000);

        assertTrue(conversationRepository.findBetween(outsider, a).isEmpty());
        assertTrue(conversationRepository.findForUser(outsider).isEmpty());
    }

    @Test
    void allMessagesForUserIncludeSentAndReceivedButNotOthers() {
        String a = newUser();
        String b = newUser();
        String c = newUser();
        save(a, b, "sent by a", 1000);
        save(c, a, "received by a", 2000);
        save(b, c, "not for a", 3000);

        List<Message> result = conversationRepository.findForUser(a);

        assertEquals(2, result.size());
        assertTrue(result.stream().noneMatch(m -> m.getContent().equals("not for a")));
    }
}
