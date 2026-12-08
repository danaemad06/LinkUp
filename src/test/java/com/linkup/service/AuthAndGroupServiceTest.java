package com.linkup.service;

import com.linkup.model.User;
import com.linkup.repository.GroupRepository.GroupInfo;
import com.linkup.repository.UserRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for registration, login and group rules.
 * Uses a separate SQLite file under target/ so the real linkup.db is not touched.
 * Usernames are random, so the tests can be re-run without cleaning the database.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:sqlite:target/linkup-auth-test.db")
class AuthAndGroupServiceTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private GroupService groupService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // A unique valid username for each call
    private String newName() {
        return "user_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    // ---------- Registration ----------

    @Test
    void registerValidUserStoresBcryptHashNotPlaintext() {
        String name = newName();
        long id = authService.register(name, "password123");

        assertTrue(id > 0);
        User stored = userRepository.findByUsername(name);
        assertNotNull(stored);
        assertNotEquals("password123", stored.getPasswordHash());
        assertTrue(stored.getPasswordHash().startsWith("$2"), "Hash should be BCrypt format");
    }

    @Test
    void registerDuplicateUsernameIsRejected() {
        String name = newName();
        authService.register(name, "password123");

        assertThrows(IllegalStateException.class, () -> authService.register(name, "otherpass123"));
    }

    @Test
    void registerInvalidUsernameIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> authService.register("ab", "password123"));
        assertThrows(IllegalArgumentException.class, () -> authService.register("bad name!", "password123"));
        assertThrows(IllegalArgumentException.class, () -> authService.register(null, "password123"));
    }

    @Test
    void registerShortPasswordIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> authService.register(newName(), "short"));
    }

    // ---------- Login ----------

    @Test
    void authenticateWithCorrectPasswordReturnsUser() {
        String name = newName();
        long id = authService.register(name, "password123");

        User user = authService.authenticate(name, "password123");
        assertNotNull(user);
        assertEquals(id, user.getId());
    }

    @Test
    void authenticateWithWrongPasswordOrUnknownUserReturnsNull() {
        String name = newName();
        authService.register(name, "password123");

        assertNull(authService.authenticate(name, "wrongpassword"));
        assertNull(authService.authenticate(newName(), "password123"));
        assertNull(authService.authenticate(null, null));
    }

    // ---------- Groups ----------

    @Test
    void createGroupAddsCreatorAndMembers() {
        long a = authService.register(newName(), "password123");
        long b = authService.register(newName(), "password123");
        long c = authService.register(newName(), "password123");

        GroupInfo group = groupService.createGroup(a, "Study group", List.of(b, c));

        assertEquals("Study group", group.name());
        assertEquals(a, group.ownerId());
        assertEquals(Set.of(a, b, c), new HashSet<>(group.memberIds()));
    }

    @Test
    void creatorListedAsMemberIsNotDuplicated() {
        long a = authService.register(newName(), "password123");
        long b = authService.register(newName(), "password123");

        GroupInfo group = groupService.createGroup(a, "Pair", List.of(a, b));

        assertEquals(2, group.memberIds().size());
    }

    @Test
    void nonMemberIsNotAMemberAndDoesNotSeeTheGroup() {
        long a = authService.register(newName(), "password123");
        long b = authService.register(newName(), "password123");
        long outsider = authService.register(newName(), "password123");

        GroupInfo group = groupService.createGroup(a, "Private group", List.of(b));

        assertTrue(groupService.isMember(group.id(), a));
        assertTrue(groupService.isMember(group.id(), b));
        assertFalse(groupService.isMember(group.id(), outsider));
        assertTrue(groupService.getGroupsForUser(outsider).stream()
                .noneMatch(g -> g.id() == group.id()));
        assertTrue(groupService.getGroupsForUser(b).stream()
                .anyMatch(g -> g.id() == group.id()));
    }

    @Test
    void createGroupWithUnknownMemberIsRejectedAndLeavesNoGroup() {
        long a = authService.register(newName(), "password123");
        Integer before = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM chat_groups", Integer.class);

        assertThrows(IllegalArgumentException.class,
                () -> groupService.createGroup(a, "Ghost group", List.of(999999999L)));

        Integer after = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM chat_groups", Integer.class);
        assertEquals(before, after);
    }

    @Test
    void createGroupWithBadNameOrNoMembersIsRejected() {
        long a = authService.register(newName(), "password123");
        long b = authService.register(newName(), "password123");

        assertThrows(IllegalArgumentException.class, () -> groupService.createGroup(a, "  ", List.of(b)));
        assertThrows(IllegalArgumentException.class, () -> groupService.createGroup(a, "Solo", List.of()));
        assertThrows(IllegalArgumentException.class, () -> groupService.createGroup(a, "Solo", List.of(a)));
    }
}
