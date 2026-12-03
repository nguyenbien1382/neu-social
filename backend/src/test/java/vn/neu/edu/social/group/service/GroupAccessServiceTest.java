package vn.neu.edu.social.group.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** UC04: who may read and post in a group. */
@ExtendWith(MockitoExtension.class)
class GroupAccessServiceTest {

    private static final Long GROUP = 5L;
    private static final Long USER = 1L;

    @Mock StudyGroupRepository groupRepository;
    @Mock GroupMemberRepository memberRepository;
    @InjectMocks GroupAccessService service;

    private void group(GroupPrivacy privacy, GroupStatus status) {
        StudyGroup g = new StudyGroup();
        g.setPrivacy(privacy);
        g.setStatus(status);
        when(groupRepository.findById(GROUP)).thenReturn(Optional.of(g));
    }

    private void membership(MemberStatus status) {
        GroupMemberId id = new GroupMemberId(GROUP, USER);
        when(memberRepository.findById(id))
                .thenReturn(Optional.of(new GroupMember(id, GroupRole.MEMBER, status)));
    }

    @Test
    void publicGroup_canBeReadByNonMembers() {
        group(GroupPrivacy.PUBLIC, GroupStatus.ACTIVE);

        assertTrue(service.canViewGroupContent(USER, GROUP));
    }

    @Test
    void publicGroup_canOnlyBePostedInByMembers() {
        group(GroupPrivacy.PUBLIC, GroupStatus.ACTIVE);
        when(memberRepository.findById(any())).thenReturn(Optional.empty());

        assertFalse(service.canPostInGroup(USER, GROUP));
    }

    @Test
    void privateGroup_isClosedWhileTheJoinRequestIsPending() {
        group(GroupPrivacy.PRIVATE, GroupStatus.ACTIVE);
        membership(MemberStatus.PENDING);

        assertFalse(service.canViewGroupContent(USER, GROUP));
        assertFalse(service.canPostInGroup(USER, GROUP));
    }

    @Test
    void privateGroup_opensAfterApproval() {
        group(GroupPrivacy.PRIVATE, GroupStatus.ACTIVE);
        membership(MemberStatus.JOINED);

        assertTrue(service.canViewGroupContent(USER, GROUP));
        assertTrue(service.canPostInGroup(USER, GROUP));
    }

    @Test
    void lockedGroup_isClosedToEveryone() {
        group(GroupPrivacy.PUBLIC, GroupStatus.LOCKED);

        assertFalse(service.canViewGroupContent(USER, GROUP));
        assertFalse(service.canPostInGroup(USER, GROUP));
        assertFalse(service.isModerator(USER, GROUP));
        assertFalse(service.isOwner(USER, GROUP));
    }
}
