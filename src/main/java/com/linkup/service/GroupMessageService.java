package com.linkup.service;

import com.linkup.repository.GroupMessageRepository;
import com.linkup.repository.GroupMessageRepository.GroupMessage;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Rules for group messages: only members can send or read, and a retry with the
 * same client message ID returns the original message instead of a duplicate.
 */
@Service
public class GroupMessageService {

    private static final int MAX_CONTENT_LENGTH = 5000;
    private static final int MAX_PAGE_SIZE = 500;

    /** Thrown when a user who is not a member tries to send to or read a group. */
    public static class NotMemberException extends RuntimeException {
        public NotMemberException() {
            super("You are not a member of this group");
        }
    }

    /** The stored message and whether it was already stored before this call. */
    public record SendResult(GroupMessage message, boolean duplicate) {
    }

    private final GroupMessageRepository repository;
    private final GroupService groupService;

    public GroupMessageService(GroupMessageRepository repository, GroupService groupService) {
        this.repository = repository;
        this.groupService = groupService;
    }

    @Transactional
    public SendResult send(long userId, long groupId, String clientMessageId, String content) {
        if (clientMessageId == null || clientMessageId.isBlank() || clientMessageId.length() > 100) {
            throw new IllegalArgumentException("clientMessageId is required (max 100 characters)");
        }
        if (content == null || content.isBlank() || content.length() > MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException("Message content must be 1-" + MAX_CONTENT_LENGTH + " characters");
        }
        if (!groupService.isMember(groupId, userId)) {
            throw new NotMemberException();
        }

        boolean inserted = repository.insertIfAbsent(groupId, userId, clientMessageId, content);
        GroupMessage stored = repository.findBySenderAndClientId(userId, clientMessageId);

        // Same client ID reused for a different message is a conflict, not a retry
        if (!inserted && (stored.groupId() != groupId || !stored.content().equals(content))) {
            throw new IllegalStateException("clientMessageId was already used for a different message");
        }
        return new SendResult(stored, !inserted);
    }

    /** Messages after the given server ID, only for members. */
    public List<GroupMessage> history(long userId, long groupId, long afterId, int limit) {
        if (!groupService.isMember(groupId, userId)) {
            throw new NotMemberException();
        }
        int pageSize = Math.max(1, Math.min(limit, MAX_PAGE_SIZE));
        return repository.findAfter(groupId, Math.max(0, afterId), pageSize);
    }
}
