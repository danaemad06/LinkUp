package com.linkup.service;

import com.linkup.repository.GroupMessageRepository.GroupMessage;
import com.linkup.repository.GroupRepository.GroupInfo;
import com.linkup.service.GroupMessageService.NotMemberException;
import com.linkup.service.GroupMessageService.SendResult;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for group messages: membership, duplicate prevention and history after an ID.
 * Uses its own SQLite file under target/ and random usernames, so it can be re-run.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:sqlite:target/linkup-groupmsg-test.db")
class GroupMessageServiceTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private GroupService groupService;

    @Autowired
    private GroupMessageService groupMessageService;

    private long newUser() {
        String name = "user_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        return authService.register(name, "password123");
    }

    private String newClientId() {
        return UUID.randomUUID().toString();
    }

    @Test
    void memberSendsAndOtherMemberReadsWithServerId() {
        long a = newUser();
        long b = newUser();
        GroupInfo group = groupService.createGroup(a, "Team", List.of(b));

        SendResult sent = groupMessageService.send(a, group.id(), newClientId(), "hello team");

        assertTrue(sent.message().id() > 0);
        assertFalse(sent.duplicate());
        List<GroupMessage> seenByB = groupMessageService.history(b, group.id(), 0, 100);
        assertEquals(1, seenByB.size());
        assertEquals("hello team", seenByB.get(0).content());
        assertEquals(a, seenByB.get(0).senderId());
    }

    @Test
    void nonMemberCannotSendOrRead() {
        long a = newUser();
        long b = newUser();
        long outsider = newUser();
        GroupInfo group = groupService.createGroup(a, "Private", List.of(b));
        groupMessageService.send(a, group.id(), newClientId(), "secret");

        assertThrows(NotMemberException.class,
                () -> groupMessageService.send(outsider, group.id(), newClientId(), "let me in"));
        assertThrows(NotMemberException.class,
                () -> groupMessageService.history(outsider, group.id(), 0, 100));
    }

    @Test
    void retryWithSameClientIdReturnsOriginalAndStoresOnce() {
        long a = newUser();
        long b = newUser();
        GroupInfo group = groupService.createGroup(a, "Retry", List.of(b));
        String clientId = newClientId();

        SendResult first = groupMessageService.send(a, group.id(), clientId, "once");
        SendResult retry = groupMessageService.send(a, group.id(), clientId, "once");

        assertEquals(first.message().id(), retry.message().id());
        assertTrue(retry.duplicate());
        assertEquals(1, groupMessageService.history(a, group.id(), 0, 100).size());
    }

    @Test
    void sameClientIdWithDifferentContentIsRejected() {
        long a = newUser();
        long b = newUser();
        GroupInfo group = groupService.createGroup(a, "Conflict", List.of(b));
        String clientId = newClientId();
        groupMessageService.send(a, group.id(), clientId, "original");

        assertThrows(IllegalStateException.class,
                () -> groupMessageService.send(a, group.id(), clientId, "something else"));
    }

    @Test
    void historyAfterIdReturnsOnlyLaterMessagesInOrder() {
        long a = newUser();
        long b = newUser();
        GroupInfo group = groupService.createGroup(a, "Order", List.of(b));
        long firstId = groupMessageService.send(a, group.id(), newClientId(), "one").message().id();
        groupMessageService.send(b, group.id(), newClientId(), "two");
        groupMessageService.send(a, group.id(), newClientId(), "three");

        List<GroupMessage> later = groupMessageService.history(b, group.id(), firstId, 100);

        assertEquals(2, later.size());
        assertEquals("two", later.get(0).content());
        assertEquals("three", later.get(1).content());
        assertTrue(later.get(0).id() < later.get(1).id());
    }

    @Test
    void emptyContentOrMissingClientIdIsRejected() {
        long a = newUser();
        long b = newUser();
        GroupInfo group = groupService.createGroup(a, "Validation", List.of(b));

        assertThrows(IllegalArgumentException.class,
                () -> groupMessageService.send(a, group.id(), newClientId(), "   "));
        assertThrows(IllegalArgumentException.class,
                () -> groupMessageService.send(a, group.id(), " ", "hello"));
    }
}
