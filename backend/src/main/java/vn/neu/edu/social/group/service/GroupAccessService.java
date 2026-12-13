package vn.neu.edu.social.group.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import vn.neu.edu.social.group.GroupAccessChecker;
import vn.neu.edu.social.group.entity.GroupMember;
import vn.neu.edu.social.group.entity.GroupMemberId;
import vn.neu.edu.social.group.entity.GroupPrivacy;
import vn.neu.edu.social.group.entity.GroupRole;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.group.entity.MemberStatus;
import vn.neu.edu.social.group.entity.StudyGroup;
import vn.neu.edu.social.group.repository.GroupMemberRepository;
import vn.neu.edu.social.group.repository.StudyGroupRepository;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class GroupAccessService implements GroupAccessChecker {

    private final StudyGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;

    @Override
    public boolean canViewGroupContent(Long accountId, Long groupId) {
        return activeGroup(groupId)
                .map(g -> g.getPrivacy() == GroupPrivacy.PUBLIC || isJoined(accountId, groupId))
                .orElse(false);
    }

    @Override
    public boolean canPostInGroup(Long accountId, Long groupId) {
        return activeGroup(groupId).isPresent() && isJoined(accountId, groupId);
    }

    @Override
    public boolean isPublicGroup(Long groupId) {
        return activeGroup(groupId).map(g -> g.getPrivacy() == GroupPrivacy.PUBLIC).orElse(false);
    }

    @Override
    public boolean isOwner(Long accountId, Long groupId) {
        return activeGroup(groupId).isPresent()
                && membership(accountId, groupId)
                        .map(m -> m.getStatus() == MemberStatus.JOINED && m.getRole() == GroupRole.OWNER)
                        .orElse(false);
    }

    @Override
    public boolean isModerator(Long accountId, Long groupId) {
        return activeGroup(groupId).isPresent()
                && membership(accountId, groupId)
                        .map(m -> m.getStatus() == MemberStatus.JOINED && m.getRole().canModerate())
                        .orElse(false);
    }

    @Override
    public boolean isDeletedGroup(Long groupId) {
        return groupRepository.findById(groupId)
                .map(g -> g.getStatus() == GroupStatus.DELETED)
                .orElse(true);
    }

    public boolean isJoined(Long accountId, Long groupId) {
        return membership(accountId, groupId).map(m -> m.getStatus() == MemberStatus.JOINED).orElse(false);
    }

    private Optional<GroupMember> membership(Long accountId, Long groupId) {
        return memberRepository.findById(new GroupMemberId(groupId, accountId));
    }

    private Optional<StudyGroup> activeGroup(Long groupId) {
        return groupRepository.findById(groupId).filter(g -> g.getStatus() == GroupStatus.ACTIVE);
    }
}
