package com.linkup.service;

import com.linkup.repository.GroupRepository;
import com.linkup.repository.GroupRepository.GroupInfo;
import com.linkup.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Group rules. Membership is fixed at creation: everyone who is a member
 * can read the whole group history, and nobody else can.
 */
@Service
public class GroupService {

    private static final int MAX_MEMBERS = 50;

    private final GroupRepository groupRepository;
    private final UserRepository userRepository;

    public GroupService(GroupRepository groupRepository, UserRepository userRepository) {
        this.groupRepository = groupRepository;
        this.userRepository = userRepository;
    }

    /**
     * Creates a group and its memberships in one transaction.
     * The creator is always added as a member.
     */
    @Transactional
    public GroupInfo createGroup(long creatorId, String name, List<Long> memberIds) {
        if (name == null || name.isBlank() || name.trim().length() > 50) {
            throw new IllegalArgumentException("Group name must be 1-50 characters");
        }
        if (memberIds == null || memberIds.isEmpty()) {
            throw new IllegalArgumentException("A group needs at least one other member");
        }

        // Remove duplicates and always include the creator
        Set<Long> members = new LinkedHashSet<>();
        members.add(creatorId);
        members.addAll(memberIds);

        if (members.size() < 2) {
            throw new IllegalArgumentException("A group needs at least one other member");
        }
        if (members.size() > MAX_MEMBERS) {
            throw new IllegalArgumentException("A group can have at most " + MAX_MEMBERS + " members");
        }
        for (Long memberId : members) {
            if (memberId == null || userRepository.findById(memberId) == null) {
                throw new IllegalArgumentException("Unknown user ID: " + memberId);
            }
        }

        long groupId = groupRepository.insertGroup(name.trim(), creatorId);
        for (Long memberId : members) {
            groupRepository.addMember(groupId, memberId);
        }
        return groupRepository.findById(groupId);
    }

    /** Groups the user belongs to. */
    public List<GroupInfo> getGroupsForUser(long userId) {
        return groupRepository.findGroupsForUser(userId);
    }

    /** Used by the messaging code before sending to or reading from a group. */
    public boolean isMember(long groupId, long userId) {
        return groupRepository.isMember(groupId, userId);
    }
}
