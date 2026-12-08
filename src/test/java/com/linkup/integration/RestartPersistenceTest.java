package com.linkup.integration;

import com.linkup.LinkupApplication;
import com.linkup.model.Message;
import com.linkup.model.MessageStatus;
import com.linkup.repository.ConversationRepository;
import com.linkup.repository.GroupMessageRepository.GroupMessage;
import com.linkup.repository.GroupRepository.GroupInfo;
import com.linkup.repository.MessageRepository;
import com.linkup.service.AuthService;
import com.linkup.service.GroupMessageService;
import com.linkup.service.GroupService;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Restart check: data written by one running application must still be there
 * after that application is shut down and a new one starts on the same database file.
 * Uses its own database file under target/ and random names, so it can be re-run.
 */
class RestartPersistenceTest {

    // Command-line arguments override application.properties (port 8080 and linkup.db)
    private static final String[] ARGS = {
            "--spring.datasource.url=jdbc:sqlite:target/linkup-restart-test.db",
            "--server.port=0",
            "--spring.main.banner-mode=off"
    };

    // Starts a complete application (web server on a random port) on the shared test database file
    private ConfigurableApplicationContext startApplication() {
        return new SpringApplicationBuilder(LinkupApplication.class).run(ARGS);
    }

    @Test
    void accountsGroupsAndMessagesSurviveRestart() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String nameA = "alice_" + suffix;
        String nameB = "bob_" + suffix;
        long aId;
        long bId;
        long groupId;

        // First run: create data, then shut down completely
        try (ConfigurableApplicationContext first = startApplication()) {
            AuthService auth = first.getBean(AuthService.class);
            aId = auth.register(nameA, "password123");
            bId = auth.register(nameB, "password123");

            GroupInfo group = first.getBean(GroupService.class).createGroup(aId, "Persistent group", List.of(bId));
            groupId = group.id();

            first.getBean(GroupMessageService.class)
                    .send(aId, groupId, UUID.randomUUID().toString(), "group message survives");

            first.getBean(MessageRepository.class).saveMessage(new Message(
                    UUID.randomUUID().toString(), String.valueOf(aId), String.valueOf(bId),
                    "private message survives", System.currentTimeMillis(), MessageStatus.SENT));
        }

        // Second run: a brand new application on the same file must see everything
        try (ConfigurableApplicationContext second = startApplication()) {
            AuthService auth = second.getBean(AuthService.class);
            assertNotNull(auth.authenticate(nameA, "password123"), "alice can still log in");
            assertNotNull(auth.authenticate(nameB, "password123"), "bob can still log in");

            List<GroupInfo> groupsOfB = second.getBean(GroupService.class).getGroupsForUser(bId);
            assertTrue(groupsOfB.stream().anyMatch(g -> g.id() == groupId), "group still exists for bob");

            List<GroupMessage> groupHistory = second.getBean(GroupMessageService.class)
                    .history(bId, groupId, 0, 100);
            assertEquals(1, groupHistory.size());
            assertEquals("group message survives", groupHistory.get(0).content());

            List<Message> privateHistory = second.getBean(ConversationRepository.class)
                    .findBetween(String.valueOf(aId), String.valueOf(bId));
            assertEquals(1, privateHistory.size());
            assertEquals("private message survives", privateHistory.get(0).getContent());
        }
    }
}
