package vn.neu.edu.social.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.Account;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.repository.AccountCleanupRepository;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.chat.service.ConversationService;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.realtime.WebSocketSessionRegistry;
import vn.neu.edu.social.file.service.FileStorageService;
import vn.neu.edu.social.group.entity.GroupMember;
import vn.neu.edu.social.group.entity.GroupRole;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.group.entity.MemberStatus;
import vn.neu.edu.social.group.entity.StudyGroup;
import vn.neu.edu.social.group.repository.GroupInviteRepository;
import vn.neu.edu.social.group.repository.GroupMemberRepository;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.profile.entity.Profile;
import vn.neu.edu.social.profile.entity.ProfileVisibility;
import vn.neu.edu.social.profile.repository.ProfileRepository;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * "Xóa tài khoản". The account row stays (old messages, reports and admin logs still point at it) but is
 * anonymised and set to DELETED, so the user disappears everywhere, can never log in again and the
 * email address is free to register again. Their posts and comments are deleted, they leave every
 * group and group chat, and their relationships, likes, saves and notifications are removed.
 * Direct chats keep their messages for the other person, shown under "Người dùng".
 */
@Service
@RequiredArgsConstructor
public class AccountDeletionService {

    private final AccountRepository accountRepository;
    private final ProfileRepository profileRepository;
    private final AccountCleanupRepository cleanup;
    private final GroupMemberRepository groupMemberRepository;
    private final GroupInviteRepository groupInviteRepository;
    private final StudyGroupRepository groupRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final ConversationService conversationService;
    private final NotificationService notificationService;
    private final FileStorageService fileStorageService;
    private final PasswordEncoder passwordEncoder;
    private final WebSocketSessionRegistry sessionRegistry;

    @Transactional
    public void delete(AuthUser me, String password) {
        Account account = accountRepository.findById(me.id())
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "Unauthorized"));
        if (account.getRole() != AccountRole.USER) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không thể xóa tài khoản quản trị");
        }
        if (!passwordEncoder.matches(password, account.getPasswordHash())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Mật khẩu không đúng");
        }

        deleteOwnedGroups(me.id());
        Long id = me.id();

        // Group chats: leave them like a member would (another member becomes admin, empty chats go away)
        for (Long conversationId : cleanup.findGroupChatIds(id)) {
            conversationService.leave(me, conversationId);
        }

        // Own content. Notifications about the posts, their comments, own comments, and cascade-deleted replies go too
        List<Long> postIds = cleanup.findLivePostIds(id);
        Set<Long> commentIdsToForget = new LinkedHashSet<>(cleanup.findLiveCommentIds(id));
        if (!postIds.isEmpty()) {
            commentIdsToForget.addAll(commentRepository.findIdsByPostIdIn(postIds));
            commentRepository.softDeleteByPostIdIn(postIds);
        }
        cleanup.deletePosts(id);
        notificationService.forgetTargets("POST", postIds);
        cleanup.deleteComments(id);
        // Cascade-delete up to two levels of replies below deleted comments and forget their notifications
        for (int pass = 0; pass < 2; pass++) {
            List<Long> cascadeIds = cleanup.findVisibleRepliesOfDeletedComments();
            if (cascadeIds.isEmpty()) break;
            commentIdsToForget.addAll(cascadeIds);
            cleanup.deleteRepliesOfDeletedComments();
        }
        cleanup.clearDeletedAcceptedAnswers();
        notificationService.forgetTargets("COMMENT", commentIdsToForget);

        cleanup.deleteFriendships(id);
        cleanup.deleteFollows(id);
        cleanup.deleteBlocks(id);
        cleanup.deleteChatBlocks(id);
        cleanup.deleteCourseFollows(id);
        cleanup.deletePostLikes(id);
        cleanup.deleteCommentLikes(id);
        cleanup.deleteSavedPosts(id);
        cleanup.deletePollVotes(id);
        cleanup.deleteMessageReactions(id);
        cleanup.deleteGroupMemberships(id);
        cleanup.deleteGroupInvites(id);
        cleanup.deleteGroupBans(id);
        cleanup.deleteReceivedNotifications(id);
        cleanup.deleteNotificationActors(id);
        cleanup.reconcileGroupedNotifications(id);
        cleanup.deleteOrphanedActorNotifications(id);
        cleanup.deleteNotificationPreferences(id);
        cleanup.deleteSearchHistory(id);
        cleanup.deleteVerificationCodes(id);

        profileRepository.findById(id).ifPresent(this::anonymise);
        account.setEmail("deleted-" + id + "-" + UUID.randomUUID().toString().substring(0, 8) + "@deleted.invalid");
        account.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        account.setStatus(AccountStatus.DELETED);
        account.setLockedUntil(null);
        account.revokeTokens();
        sessionRegistry.disconnectAccount(id);
    }

    /**
     * An ACTIVE group I own goes with me only if no other active member is in it; otherwise the owner
     * must hand it over first. A LOCKED group cannot be transferred via the UI, so if active members
     * exist ownership automatically moves to the earliest moderator/member so deletion never deadlocks.
     */
    private void deleteOwnedGroups(Long me) {
        List<String> blocking = new ArrayList<>();
        List<StudyGroup> empty = new ArrayList<>();
        List<GroupMember> lockedTransfers = new ArrayList<>();
        for (GroupMember m : groupMemberRepository.findByIdAccountIdAndRole(me, GroupRole.OWNER)) {
            StudyGroup g = groupRepository.findById(m.getId().getGroupId()).orElse(null);
            if (g == null || g.getStatus() == GroupStatus.DELETED) continue;
            long activeOthers = Math.max(0,
                    groupMemberRepository.countActiveByGroupIdAndStatus(g.getId(), MemberStatus.JOINED) - 1);
            if (activeOthers > 0) {
                if (g.getStatus() == GroupStatus.LOCKED) {
                    lockedTransfers.add(m);
                } else {
                    blocking.add(g.getName());
                }
            } else {
                empty.add(g);
            }
        }
        if (!blocking.isEmpty()) {
            throw new AppException(HttpStatus.CONFLICT,
                    "Hãy chuyển quyền quản trị các nhóm sau trước khi xóa tài khoản: " + String.join(", ", blocking));
        }
        for (GroupMember ownerRow : lockedTransfers) {
            List<GroupMember> successors = groupMemberRepository.findActiveSuccessors(ownerRow.getId().getGroupId(), me);
            if (!successors.isEmpty()) {
                ownerRow.setRole(GroupRole.MEMBER);
                groupMemberRepository.saveAndFlush(ownerRow);
                successors.get(0).setRole(GroupRole.OWNER);
                groupMemberRepository.saveAndFlush(successors.get(0));
            }
        }
        for (StudyGroup g : empty) {
            String oldAvatar = g.getAvatarUrl();
            g.setStatus(GroupStatus.DELETED);
            g.setAvatarUrl(null);
            if (oldAvatar != null) {
                fileStorageService.unpublishAvatar(oldAvatar);
            }
            groupInviteRepository.deleteByGroupId(g.getId());
            notificationService.forgetTargets("GROUP", List.of(g.getId()));
            List<Long> groupPostIds = postRepository.findIdsByGroupId(g.getId());
            postRepository.softDeleteByGroupId(g.getId());
            notificationService.forgetTargets("POST", groupPostIds);
            if (!groupPostIds.isEmpty()) {
                List<Long> groupCommentIds = commentRepository.findIdsByPostIdIn(groupPostIds);
                commentRepository.softDeleteByPostIdIn(groupPostIds);
                notificationService.forgetTargets("COMMENT", groupCommentIds);
            }
        }
    }

    private void anonymise(Profile p) {
        String oldAvatar = p.getAvatarUrl();
        p.setFullName("Người dùng đã xóa");
        p.setAvatarUrl(null);
        p.setBio(null);
        p.setStudentCode(null);
        p.setClassName(null);
        p.setMajor(null);
        p.setCohort(null);
        p.setVisibility(ProfileVisibility.PRIVATE);
        if (oldAvatar != null) {
            fileStorageService.unpublishAvatar(oldAvatar);
        }
    }
}
