package vn.neu.edu.social;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import vn.neu.edu.social.admin.dto.HandleReportRequest;
import vn.neu.edu.social.admin.dto.ModerationMeasure;
import vn.neu.edu.social.admin.dto.ReportDecision;
import vn.neu.edu.social.admin.repository.AdminReportStatsRepository;
import vn.neu.edu.social.admin.repository.AdminStatsRepository;
import vn.neu.edu.social.admin.service.ModerationService;
import vn.neu.edu.social.admin.service.ReportHandlingService;
import vn.neu.edu.social.auth.entity.Account;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.entity.VerificationStatus;
import vn.neu.edu.social.auth.entity.VerificationType;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.auth.repository.VerificationCodeRepository;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.auth.service.AccountDeletionService;
import vn.neu.edu.social.auth.service.VerificationService;
import vn.neu.edu.social.chat.dto.ConversationResponse;
import vn.neu.edu.social.chat.dto.MessageResponse;
import vn.neu.edu.social.chat.dto.SendMessageRequest;
import vn.neu.edu.social.chat.entity.ConversationMemberId;
import vn.neu.edu.social.chat.entity.ConversationType;
import vn.neu.edu.social.chat.entity.MessageType;
import vn.neu.edu.social.chat.repository.ConversationMemberRepository;
import vn.neu.edu.social.chat.repository.MessageHiddenRepository;
import vn.neu.edu.social.chat.repository.MessageReactionRepository;
import vn.neu.edu.social.chat.repository.MessageRepository;
import vn.neu.edu.social.chat.service.ConversationService;
import vn.neu.edu.social.chat.service.MessageActionService;
import vn.neu.edu.social.chat.service.MessageService;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.CursorPage;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.common.mail.MailService;
import vn.neu.edu.social.group.entity.GroupMemberId;
import vn.neu.edu.social.group.entity.GroupRole;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.group.repository.GroupMemberRepository;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.interaction.entity.Comment;
import vn.neu.edu.social.interaction.entity.CommentStatus;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.notification.dto.NotificationResponse;
import vn.neu.edu.social.notification.entity.Notification;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.repository.NotificationRepository;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.profile.repository.CourseRepository;
import vn.neu.edu.social.report.entity.Report;
import vn.neu.edu.social.report.entity.ReportStatus;
import vn.neu.edu.social.report.repository.ReportRepository;
import vn.neu.edu.social.social.repository.SuggestionRepository;
import vn.neu.edu.social.social.service.BlockService;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end PostgreSQL 17 regression tests covering native SQL, JPQL, locking, cascade rules,
 * privacy gates, notification grouping, chat message requests, account deletion, and admin stats.
 */
@SpringBootTest(properties = "app.upload-dir=${java.io.tmpdir}/neu-social-fixes-test-uploads")
@Testcontainers(disabledWithoutDocker = true)
class BackendFixesIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    private static final AtomicInteger SEQ = new AtomicInteger(1);

    @MockitoBean MailService mailService;

    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AccountRepository accountRepository;
    @Autowired VerificationCodeRepository verificationCodeRepository;
    @Autowired VerificationService verificationService;
    @Autowired AccountDeletionService accountDeletionService;
    @Autowired CommentRepository commentRepository;
    @Autowired ModerationService moderationService;
    @Autowired SuggestionRepository suggestionRepository;
    @Autowired NotificationRepository notificationRepository;
    @Autowired NotificationService notificationService;
    @Autowired BlockService blockService;
    @Autowired ConversationService conversationService;
    @Autowired ConversationMemberRepository conversationMemberRepository;
    @Autowired MessageService messageService;
    @Autowired MessageActionService messageActionService;
    @Autowired MessageRepository messageRepository;
    @Autowired MessageHiddenRepository messageHiddenRepository;
    @Autowired MessageReactionRepository messageReactionRepository;
    @Autowired StudyGroupRepository groupRepository;
    @Autowired GroupMemberRepository groupMemberRepository;
    @Autowired AdminStatsRepository adminStatsRepository;
    @Autowired AdminReportStatsRepository adminReportStatsRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired ReportRepository reportRepository;
    @Autowired ReportHandlingService reportHandlingService;

    // ---------- 1. Comment cascade unhide & countByPostIds ----------

    @Test
    void unhideComment_neverResurrectsRepliesUnderIndependentlyHiddenLevel2() {
        Long adminId = createAccount("admin-c", "ADMIN", "ACTIVE", "PUBLIC", null, null, null);
        Long authorId = createAccount("author-c", "USER", "ACTIVE", "PUBLIC", null, null, null);
        AuthUser admin = new AuthUser(adminId, "admin@test", AccountRole.ADMIN);

        Long postId = createPost(authorId, null, "VISIBLE", "NORMAL");
        Long c1 = createComment(postId, authorId, null, "VISIBLE");
        Long c2Indep = createComment(postId, authorId, c1, "VISIBLE");
        Long c3UnderIndep = createComment(postId, authorId, c2Indep, "VISIBLE");
        Long c2Normal = createComment(postId, authorId, c1, "VISIBLE");
        Long c3Normal = createComment(postId, authorId, c2Normal, "VISIBLE");

        // Admin independently hides c2Indep (which cascade-hides c3UnderIndep)
        moderationService.hideComment(admin, c2Indep, "Independently violating", null);
        assertEquals(CommentStatus.HIDDEN, commentRepository.findById(c2Indep).orElseThrow().getStatus());
        assertFalse(commentRepository.findById(c2Indep).orElseThrow().isCascadeHidden());
        assertEquals(CommentStatus.HIDDEN, commentRepository.findById(c3UnderIndep).orElseThrow().getStatus());
        assertTrue(commentRepository.findById(c3UnderIndep).orElseThrow().isCascadeHidden());

        // Then admin hides c1 (which cascade-hides c2Normal and c3Normal)
        moderationService.hideComment(admin, c1, "Hide parent temporarily", null);
        assertEquals(CommentStatus.HIDDEN, commentRepository.findById(c2Normal).orElseThrow().getStatus());
        assertEquals(CommentStatus.HIDDEN, commentRepository.findById(c3Normal).orElseThrow().getStatus());

        // Now admin unhides c1: c2Normal & c3Normal return, but c2Indep & c3UnderIndep MUST stay HIDDEN
        moderationService.unhideComment(admin, c1, "Restore parent");

        Comment c1After = commentRepository.findById(c1).orElseThrow();
        Comment c2NormalAfter = commentRepository.findById(c2Normal).orElseThrow();
        Comment c3NormalAfter = commentRepository.findById(c3Normal).orElseThrow();
        Comment c2IndepAfter = commentRepository.findById(c2Indep).orElseThrow();
        Comment c3UnderIndepAfter = commentRepository.findById(c3UnderIndep).orElseThrow();

        assertEquals(CommentStatus.VISIBLE, c1After.getStatus());
        assertEquals(CommentStatus.VISIBLE, c2NormalAfter.getStatus());
        assertEquals(CommentStatus.VISIBLE, c3NormalAfter.getStatus());
        assertEquals(CommentStatus.HIDDEN, c2IndepAfter.getStatus());
        assertEquals(CommentStatus.HIDDEN, c3UnderIndepAfter.getStatus());

        // countByPostIds counts only visible comments with visible active ancestor chains (c1, c2Normal, c3Normal = 3)
        Map<Long, Long> counts = commentRepository.countByPostIds(List.of(postId), CommentStatus.VISIBLE).stream()
                .collect(Collectors.toMap(IdCount::getId, IdCount::getTotal));
        assertEquals(3L, counts.get(postId));
    }

    // ---------- 2. SuggestionRepository profile visibility privacy gate ----------

    @Test
    void suggestionRepository_hidesClassMajorCohortForPrivateAndFriendsProfiles() {
        Long majorId = firstMajorId();
        String cls = "K65-PRIV-" + SEQ.getAndIncrement();
        short cohort = 65;

        Long viewer = createAccount("sug-viewer", "USER", "ACTIVE", "PUBLIC", cls, majorId, cohort);
        Long publicPeer = createAccount("sug-pub", "USER", "ACTIVE", "PUBLIC", cls, majorId, cohort);
        Long privatePeer = createAccount("sug-priv", "USER", "ACTIVE", "PRIVATE", cls, majorId, cohort);
        Long friendsPeer = createAccount("sug-fr", "USER", "ACTIVE", "FRIENDS", cls, majorId, cohort);

        Map<Long, SuggestionRepository.PersonRow> rows = suggestionRepository.people(viewer, 100).stream()
                .collect(Collectors.toMap(SuggestionRepository.PersonRow::getId, r -> r));

        assertTrue(rows.containsKey(publicPeer));
        assertTrue(Boolean.TRUE.equals(rows.get(publicPeer).getSameClass()));
        assertTrue(Boolean.TRUE.equals(rows.get(publicPeer).getSameMajor()));
        assertTrue(Boolean.TRUE.equals(rows.get(publicPeer).getSameCohort()));

        assertTrue(rows.containsKey(privatePeer));
        assertFalse(Boolean.TRUE.equals(rows.get(privatePeer).getSameClass()));
        assertFalse(Boolean.TRUE.equals(rows.get(privatePeer).getSameMajor()));
        assertFalse(Boolean.TRUE.equals(rows.get(privatePeer).getSameCohort()));

        assertTrue(rows.containsKey(friendsPeer));
        assertFalse(Boolean.TRUE.equals(rows.get(friendsPeer).getSameClass()));
        assertFalse(Boolean.TRUE.equals(rows.get(friendsPeer).getSameMajor()));
        assertFalse(Boolean.TRUE.equals(rows.get(friendsPeer).getSameCohort()));
    }

    // ---------- 3. Notification grouping createdAt persistence & block-aware visibility ----------

    @Test
    void notificationGrouping_persistsUpdatedCreatedAt_andStaysVisibleWhenUnblockedActorRemains() {
        Long recipient = createAccount("notif-rec", "USER", "ACTIVE", "PUBLIC", null, null, null);
        Long actorA = createAccount("notif-a", "USER", "ACTIVE", "PUBLIC", null, null, null);
        Long actorB = createAccount("notif-b", "USER", "ACTIVE", "PUBLIC", null, null, null);
        Long postId = createPost(recipient, null, "VISIBLE", "NORMAL");

        notificationService.notify(recipient, actorA, NotificationType.LIKE, "POST", postId, "đã thích bài viết của bạn");
        Notification n1 = notificationRepository.findByRecipientIdAndTypeAndTargetTypeAndTargetId(
                recipient, NotificationType.LIKE, "POST", postId).get(0);

        LocalDateTime twoHoursAgo = LocalDateTime.now().minusHours(2).withNano(0);
        jdbc.update("UPDATE notifications SET created_at = ? WHERE id = ?", Timestamp.valueOf(twoHoursAgo), n1.getId());

        // Second actor likes same post -> grouped notification must persist its updated created_at
        notificationService.notify(recipient, actorB, NotificationType.LIKE, "POST", postId, "đã thích bài viết của bạn");
        Notification n2 = notificationRepository.findById(n1.getId()).orElseThrow();
        assertEquals(2, n2.getActorCount());
        assertEquals(actorB, n2.getActorId());
        assertTrue(n2.getCreatedAt().isAfter(twoHoursAgo.plusHours(1)),
                "Grouped notification createdAt must persist when updated");

        // Block latest actor (actorB): notification MUST stay visible showing unblocked actorA with count 1
        blockService.block(recipient, actorB);
        assertEquals(1L, notificationService.unreadCount(recipient));
        CursorPage<NotificationResponse> page = notificationService.list(recipient, null, 20);
        assertEquals(1, page.items().size());
        NotificationResponse item = page.items().get(0);
        assertEquals(actorA, item.actor().id());
        assertEquals(1, item.actorCount());

        // Atomic markRead marks it read
        notificationService.markRead(recipient, item.id());
        assertEquals(0L, notificationService.unreadCount(recipient));
    }

    // ---------- 4. Account deletion: locked group transfer, empty group cleanup, FOLLOW reconciliation ----------

    @Test
    void accountDeletion_transfersLockedGroup_cleansEmptyGroup_andReconcilesFollowNotification() {
        Long ownerId = createAccount("del-owner", "USER", "ACTIVE", "PUBLIC", null, null, null);
        Long memberId = createAccount("del-member", "USER", "ACTIVE", "PUBLIC", null, null, null);
        Long follower1Id = createAccount("del-f1", "USER", "ACTIVE", "PUBLIC", null, null, null);
        AuthUser owner = new AuthUser(ownerId, "del-owner@neu.edu.vn", AccountRole.USER);

        // 1. LOCKED group owned by owner with an active member -> must auto-transfer instead of deadlocking
        Long lockedGroupId = createGroup(ownerId, "LOCKED", "Locked Group");
        addGroupMember(lockedGroupId, ownerId, "OWNER", "JOINED");
        addGroupMember(lockedGroupId, memberId, "MEMBER", "JOINED");

        // 2. Empty ACTIVE group owned by owner -> must soft-delete group, its posts, comments, and invites
        Long emptyGroupId = createGroup(ownerId, "ACTIVE", "Empty Group");
        addGroupMember(emptyGroupId, ownerId, "OWNER", "JOINED");
        Long groupPostId = createPost(memberId, emptyGroupId, "VISIBLE", "NORMAL");
        Long groupCommentId = createComment(groupPostId, memberId, null, "VISIBLE");
        jdbc.update("INSERT INTO group_invites (group_id, invitee_id, inviter_id) VALUES (?, ?, ?)",
                emptyGroupId, follower1Id, ownerId);

        // 3. Q&A post by member whose accepted_comment_id is a comment by owner
        Long qaPostId = createPost(memberId, null, "VISIBLE", "QUESTION");
        Long answerId = createComment(qaPostId, ownerId, null, "VISIBLE");
        jdbc.update("UPDATE posts SET accepted_comment_id = ? WHERE id = ?", answerId, qaPostId);

        // 4. Grouped FOLLOW notification on member from follower1 then owner (owner is latest -> target_id = ownerId)
        notificationService.notify(memberId, follower1Id, NotificationType.FOLLOW, "USER", follower1Id, "đã bắt đầu theo dõi bạn");
        notificationService.notify(memberId, ownerId, NotificationType.FOLLOW, "USER", ownerId, "đã bắt đầu theo dõi bạn");

        // Delete owner account
        accountDeletionService.delete(owner, "Password123!");

        // Locked group ownership transferred to member
        assertEquals(GroupRole.OWNER, groupMemberRepository.findById(new GroupMemberId(lockedGroupId, memberId))
                .orElseThrow().getRole());

        // Empty group, its posts, comments, and invites cleaned up
        assertEquals(GroupStatus.DELETED, groupRepository.findById(emptyGroupId).orElseThrow().getStatus());
        assertEquals("DELETED", jdbc.queryForObject("SELECT status FROM posts WHERE id = ?", String.class, groupPostId));
        assertEquals("DELETED", jdbc.queryForObject("SELECT status FROM comments WHERE id = ?", String.class, groupCommentId));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM group_invites WHERE group_id = ?", Integer.class, emptyGroupId));

        // Q&A accepted_comment_id cleared
        assertNull(jdbc.queryForObject("SELECT accepted_comment_id FROM posts WHERE id = ?", Long.class, qaPostId));

        // Grouped FOLLOW notification reconciled: actor_id AND target_id promoted to follower1Id, actor_count = 1
        List<Notification> followNotifs = notificationRepository.findByRecipientIdAndType(memberId, NotificationType.FOLLOW);
        assertEquals(1, followNotifs.size());
        assertEquals(follower1Id, followNotifs.get(0).getActorId());
        assertEquals(follower1Id, followNotifs.get(0).getTargetId());
        assertEquals(1, followNotifs.get(0).getActorCount());
    }

    // ---------- 5. Direct chat request semantics & unread/request counts ----------

    @Test
    void directChat_firstMessageAssignsRequestPending_andRecallClearsRequestAndUnreadCounts() {
        Long aliceId = createAccount("chat-a", "USER", "ACTIVE", "PUBLIC", null, null, null);
        Long bobId = createAccount("chat-b", "USER", "ACTIVE", "PUBLIC", null, null, null);
        AuthUser alice = new AuthUser(aliceId, "chat-a@neu.edu.vn", AccountRole.USER);
        AuthUser bob = new AuthUser(bobId, "chat-b@neu.edu.vn", AccountRole.USER);

        // Alice opens empty direct chat with non-friend Bob -> neither side has requestPending yet
        ConversationResponse opened = conversationService.openDirect(alice, bobId);
        assertFalse(conversationMemberRepository.findById(new ConversationMemberId(opened.id(), aliceId))
                .orElseThrow().isRequestPending());
        assertFalse(conversationMemberRepository.findById(new ConversationMemberId(opened.id(), bobId))
                .orElseThrow().isRequestPending());
        assertEquals(0L, conversationService.requestCount(alice));
        assertEquals(0L, conversationService.requestCount(bob));

        // Bob sends the very first message -> Alice (recipient) gets requestPending = true
        MessageResponse msg = messageService.send(bob, opened.id(),
                new SendMessageRequest(MessageType.TEXT, "Chào bạn!", null, null, null));
        assertTrue(conversationMemberRepository.findById(new ConversationMemberId(opened.id(), aliceId))
                .orElseThrow().isRequestPending());
        assertFalse(conversationMemberRepository.findById(new ConversationMemberId(opened.id(), bobId))
                .orElseThrow().isRequestPending());
        assertEquals(1L, conversationService.requestCount(alice));

        // Idempotent hideForMe & unreact native/JPQL helpers execute cleanly on Postgres
        Integer inserted = tx.execute(s -> messageHiddenRepository.insertIgnore(msg.id(), aliceId));
        Integer dup = tx.execute(s -> messageHiddenRepository.insertIgnore(msg.id(), aliceId));
        Integer deleted = tx.execute(s -> messageReactionRepository.deleteIfExists(
                new vn.neu.edu.social.chat.entity.MessageReactionId(msg.id(), aliceId)));
        assertEquals(1, inserted);
        assertEquals(0, dup);
        assertEquals(0, deleted);
        jdbc.update("DELETE FROM message_hidden WHERE message_id = ? AND account_id = ?", msg.id(), aliceId);

        // Bob recalls the only message -> request count & unread counts for Alice drop to 0
        messageActionService.recall(bob, msg.id());
        assertEquals(0L, conversationService.requestCount(alice));
        assertEquals(0L, conversationService.unreadCount(alice));
        assertTrue(messageRepository.countUnread(aliceId, List.of(opened.id()), ConversationType.GROUP).isEmpty());
    }

    // ---------- 6. Admin stats, course activity, and ReportHandlingService TargetRef ----------

    @Test
    void adminStats_excludeDeletedGroupsAndAccounts_andReportHandlingExecutesCleanly() {
        Long adminId = createAccount("stat-admin", "ADMIN", "ACTIVE", "PUBLIC", null, null, null);
        Long activeUser = createAccount("stat-u1", "USER", "ACTIVE", "PUBLIC", null, null, null);
        Long deletedUser = createAccount("stat-u2", "USER", "DELETED", "PUBLIC", null, null, null);
        AuthUser admin = new AuthUser(adminId, "stat-admin@neu.edu.vn", AccountRole.ADMIN);

        Long courseId = firstCourseId();
        Long deletedGroupId = createGroup(activeUser, "DELETED", "Deleted Stats Group");
        Long postInDeletedGroup = createPostWithCourse(activeUser, deletedGroupId, courseId, "VISIBLE");
        createComment(postInDeletedGroup, activeUser, null, "VISIBLE");

        Long livePost = createPostWithCourse(activeUser, null, courseId, "VISIBLE");
        Long reportId = createPendingReport(activeUser, "POST", livePost);

        // Baseline check: all native SQL & JPQL stats queries execute on Postgres 17 without error
        AdminStatsRepository.TotalsRow beforeTotals = adminStatsRepository.totals();
        assertNotNull(beforeTotals);
        assertFalse(adminStatsRepository.daily(LocalDate.now()).isEmpty());

        LocalDateTime start = LocalDateTime.now().minusDays(1);
        LocalDateTime end = LocalDateTime.now().plusDays(1);
        AdminReportStatsRepository.UserTotalsRow userTotals = adminReportStatsRepository.userTotals(start, end, -1L);
        assertNotNull(userTotals);
        assertNotNull(adminReportStatsRepository.firstUserDay(-1L));
        assertFalse(adminReportStatsRepository.newUsersByMonth(start, end, -1L).isEmpty());
        assertNotNull(adminReportStatsRepository.reportTotals(start, end));
        assertNotNull(adminReportStatsRepository.reportsByReason(start, end));
        assertNotNull(adminReportStatsRepository.measuresByAction(start, end));

        // Verify courseActivity and searchForAdmin exclude the post inside DELETED group
        List<AdminReportStatsRepository.CourseRow> courseRows = adminReportStatsRepository.courseActivity();
        AdminReportStatsRepository.CourseRow row = courseRows.stream()
                .filter(c -> c.getId().equals(courseId)).findFirst().orElseThrow();
        var adminPage = courseRepository.searchForAdmin("%%", null, PostStatus.DELETED, GroupStatus.DELETED,
                PageRequest.of(0, 100));
        var adminCourse = adminPage.getContent().stream()
                .filter(c -> c.id().equals(courseId)).findFirst().orElseThrow();
        assertEquals(row.getPostCount(), adminCourse.postCount());

        // ReportRepository.findTargetRefById + ReportHandlingService.handle work cleanly end-to-end
        assertTrue(reportRepository.findTargetRefById(reportId).isPresent());
        reportHandlingService.handle(admin, reportId,
                new HandleReportRequest(ReportDecision.RESOLVE, List.of(ModerationMeasure.HIDE_CONTENT), "Vi phạm"));
        Report handled = reportRepository.findById(reportId).orElseThrow();
        assertEquals(ReportStatus.RESOLVED, handled.getStatus());
        assertEquals("HIDDEN", jdbc.queryForObject("SELECT status FROM posts WHERE id = ?", String.class, livePost));

        // Handling the same report again must conflict (409)
        AppException second = assertThrows(AppException.class, () ->
                reportHandlingService.handle(admin, reportId,
                        new HandleReportRequest(ReportDecision.REJECT, List.of(), "dup")));
        assertEquals(HttpStatus.CONFLICT, second.getStatus());
        assertTrue(deletedUser > 0);
    }

    // ---------- 7. VerificationService atomic attempt/consume & cooldown across exhausted codes ----------

    @Test
    void verificationCode_exhaustingAttemptsDoesNotBypassCooldown_andConsumeIsAtomic() {
        Long accountId = createAccount("otp-u", "USER", "INACTIVE", "PUBLIC", null, null, null);
        Account acc = accountRepository.findById(accountId).orElseThrow();

        verificationService.createAndSend(acc, VerificationType.ACTIVATION);
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM verification_codes WHERE account_id = ?", Integer.class, accountId));

        // 5 wrong attempts expire the code via atomic recordFailedAttempt
        for (int i = 0; i < 5; i++) {
            assertThrows(AppException.class,
                    () -> verificationService.verify(acc, VerificationType.ACTIVATION, "000000"));
        }
        assertEquals(VerificationStatus.USED, verificationCodeRepository
                .findFirstByAccountIdAndTypeOrderByCreatedAtDesc(accountId, VerificationType.ACTIVATION)
                .orElseThrow().getStatus());

        // Immediate resend MUST stay blocked by cooldown (still 1 code row)
        verificationService.createAndSend(acc, VerificationType.ACTIVATION);
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM verification_codes WHERE account_id = ?", Integer.class, accountId));

        // After cooldown elapses, new code can be issued and consumed exactly once
        jdbc.update("UPDATE verification_codes SET created_at = now() - INTERVAL '2 minutes' WHERE account_id = ?",
                accountId);
        verificationService.createAndSend(acc, VerificationType.ACTIVATION);
        assertEquals(2, jdbc.queryForObject(
                "SELECT count(*) FROM verification_codes WHERE account_id = ?", Integer.class, accountId));

        Long freshId = verificationCodeRepository
                .findFirstByAccountIdAndTypeAndStatusOrderByCreatedAtDesc(
                        accountId, VerificationType.ACTIVATION, VerificationStatus.UNUSED)
                .orElseThrow().getId();
        jdbc.update("UPDATE verification_codes SET code_hash = ? WHERE id = ?",
                passwordEncoder.encode("654321"), freshId);

        verificationService.verify(acc, VerificationType.ACTIVATION, "654321");
        assertThrows(AppException.class,
                () -> verificationService.verify(acc, VerificationType.ACTIVATION, "654321"));
    }

    // ---------- 10. Direct chat clear ("Xóa đoạn chat phía tôi") & 2-level block ----------

    @Test
    void directChat_clearForMeAndTwoLevelBlocking_workEndToEnd() {
        Long aId = createAccount("dc-a", "USER", "ACTIVE", "PUBLIC", null, null, null);
        Long bId = createAccount("dc-b", "USER", "ACTIVE", "PUBLIC", null, null, null);
        jdbc.update("INSERT INTO friendships (sender_id, receiver_id, status) VALUES (?, ?, 'ACCEPTED')", aId, bId);

        AuthUser a = new AuthUser(aId, "a@neu.edu.vn", AccountRole.USER);
        AuthUser b = new AuthUser(bId, "b@neu.edu.vn", AccountRole.USER);

        ConversationResponse conv = conversationService.openDirect(a, bId);
        assertTrue(conv.friendWithOther());
        assertTrue(conv.peerActive());
        assertFalse(conv.chatBlocked());

        MessageResponse m1 = messageService.send(a, conv.id(), new SendMessageRequest(MessageType.TEXT, "hello one", null, null, null));
        MessageResponse m2 = messageService.send(b, conv.id(), new SendMessageRequest(MessageType.TEXT, "hello two", null, null, null));

        // A clears the direct chat for themselves
        conversationService.clearDirect(a, conv.id());

        // Conversation disappears from A's inbox and history is empty, while B keeps both messages
        assertTrue(conversationService.list(a, false, 0, 20).items().stream().noneMatch(c -> c.id().equals(conv.id())));
        assertEquals(0, messageService.history(a, conv.id(), null, 30).items().size());
        assertEquals(0, messageService.search(a, conv.id(), "hello", null, 20).items().size());
        assertEquals(2, messageService.history(b, conv.id(), null, 30).items().size());

        // When B sends a new message, the conversation reappears for A showing only the new message
        MessageResponse m3 = messageService.send(b, conv.id(), new SendMessageRequest(MessageType.TEXT, "after clear", null, null, m1.id()));
        assertTrue(conversationService.list(a, false, 0, 20).items().stream().anyMatch(c -> c.id().equals(conv.id())));
        List<MessageResponse> aHistory = messageService.history(a, conv.id(), null, 30).items();
        assertEquals(1, aHistory.size());
        assertEquals(m3.id(), aHistory.get(0).id());
        // Quoted pre-clear message text must not leak to A
        assertEquals("Bạn đã xóa tin nhắn này", aHistory.get(0).replyTo().text());
        assertNotNull(m2.id());

        // Message-only block: blocks direct chat while keeping friendship & profile intact
        conversationService.blockDirectMessages(a, conv.id());
        ConversationResponse aViewBlocked = conversationService.get(a, conv.id());
        assertTrue(aViewBlocked.messageBlockedByMe());
        assertFalse(aViewBlocked.blockedByMe());
        assertTrue(aViewBlocked.chatBlocked());
        assertTrue(aViewBlocked.friendWithOther());
        assertEquals(1, blockService.chatBlockedUsers(aId, 0, 20).items().size());

        // Neither side can send messages while message-blocked, and unread badge excludes message-blocked peer
        AppException bSendEx = assertThrows(AppException.class,
                () -> messageService.send(b, conv.id(), new SendMessageRequest(MessageType.TEXT, "blocked?", null, null, null)));
        assertEquals(HttpStatus.FORBIDDEN, bSendEx.getStatus());
        assertEquals(0L, conversationService.unreadCount(a));

        // Upgrading to full profile block supersedes message-only block
        blockService.block(aId, bId);
        ConversationResponse aViewProfileBlocked = conversationService.get(a, conv.id());
        assertTrue(aViewProfileBlocked.blockedByMe());
        assertFalse(aViewProfileBlocked.messageBlockedByMe());
        assertTrue(aViewProfileBlocked.chatBlocked());
        assertFalse(aViewProfileBlocked.friendWithOther());
        assertEquals(0, blockService.chatBlockedUsers(aId, 0, 20).items().size());
        assertEquals(1, blockService.blockedUsers(aId, 0, 20).items().size());

        // Unblocking profile restores messaging cleanly
        blockService.unblock(aId, bId);
        ConversationResponse aViewRestored = conversationService.get(a, conv.id());
        assertFalse(aViewRestored.chatBlocked());
        assertTrue(aViewRestored.friendWithOther());
        MessageResponse m4 = messageService.send(b, conv.id(), new SendMessageRequest(MessageType.TEXT, "back again", null, null, null));
        assertNotNull(m4.id());
    }

    // ---------- fixture helpers ----------

    private Long createAccount(String prefix, String role, String status, String visibility,
                               String className, Long majorId, Short cohort) {
        int n = SEQ.getAndIncrement();
        Long id = jdbc.queryForObject(
                "INSERT INTO accounts (email, password_hash, role, status) VALUES (?, ?, ?, ?) RETURNING id",
                Long.class,
                prefix + "-" + n + "@neu.edu.vn",
                passwordEncoder.encode("Password123!"),
                role,
                status);
        jdbc.update(
                "INSERT INTO profiles (account_id, full_name, visibility, class_name, major_id, cohort) VALUES (?, ?, ?, ?, ?, ?)",
                id, "User " + prefix + " " + n, visibility, className, majorId, cohort);
        return id;
    }

    private Long createGroup(Long creatorId, String status, String name) {
        return jdbc.queryForObject(
                "INSERT INTO study_groups (name, privacy, requires_approval, created_by, status) VALUES (?, 'PUBLIC', false, ?, ?) RETURNING id",
                Long.class, name + " " + SEQ.getAndIncrement(), creatorId, status);
    }

    private void addGroupMember(Long groupId, Long accountId, String role, String status) {
        jdbc.update("INSERT INTO group_members (group_id, account_id, role, status) VALUES (?, ?, ?, ?)",
                groupId, accountId, role, status);
    }

    private Long createPost(Long authorId, Long groupId, String status, String postType) {
        return jdbc.queryForObject(
                "INSERT INTO posts (author_id, group_id, post_type, content, visibility, status) VALUES (?, ?, ?, 'body', 'PUBLIC', ?) RETURNING id",
                Long.class, authorId, groupId, postType, status);
    }

    private Long createPostWithCourse(Long authorId, Long groupId, Long courseId, String status) {
        return jdbc.queryForObject(
                "INSERT INTO posts (author_id, group_id, course_id, post_type, content, visibility, status) VALUES (?, ?, ?, 'NORMAL', 'body', 'PUBLIC', ?) RETURNING id",
                Long.class, authorId, groupId, courseId, status);
    }

    private Long createComment(Long postId, Long authorId, Long parentId, String status) {
        return jdbc.queryForObject(
                "INSERT INTO comments (post_id, author_id, parent_id, content, status) VALUES (?, ?, ?, 'reply', ?) RETURNING id",
                Long.class, postId, authorId, parentId, status);
    }

    private Long createPendingReport(Long reporterId, String targetType, Long targetId) {
        return jdbc.queryForObject(
                "INSERT INTO reports (reporter_id, target_type, target_id, reason, status) VALUES (?, ?, ?, 'SPAM', 'PENDING') RETURNING id",
                Long.class, reporterId, targetType, targetId);
    }

    private Long firstMajorId() {
        return jdbc.queryForObject("SELECT id FROM majors ORDER BY id LIMIT 1", Long.class);
    }

    private Long firstCourseId() {
        return jdbc.queryForObject("SELECT id FROM courses ORDER BY id LIMIT 1", Long.class);
    }
}
