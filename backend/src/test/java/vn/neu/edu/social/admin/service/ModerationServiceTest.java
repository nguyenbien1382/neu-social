package vn.neu.edu.social.admin.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import vn.neu.edu.social.admin.entity.AdminLog;
import vn.neu.edu.social.admin.repository.AdminLogRepository;
import vn.neu.edu.social.auth.entity.Account;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.chat.repository.ConversationMemberRepository;
import vn.neu.edu.social.chat.repository.MessageRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.realtime.RealtimePublisher;
import vn.neu.edu.social.common.realtime.WebSocketSessionRegistry;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.interaction.entity.Comment;
import vn.neu.edu.social.interaction.entity.CommentStatus;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.report.service.ReportTargetResolver;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ModerationServiceTest {

    private final AuthUser admin = new AuthUser(99L, "admin@neusocial.local", AccountRole.ADMIN);

    @Mock AccountRepository accountRepository;
    @Mock PostRepository postRepository;
    @Mock CommentRepository commentRepository;
    @Mock StudyGroupRepository groupRepository;
    @Mock ReportTargetResolver resolver;
    @Mock AdminLogRepository adminLogRepository;
    @Mock NotificationService notificationService;
    @Mock MessageRepository messageRepository;
    @Mock ConversationMemberRepository conversationMemberRepository;
    @Mock RealtimePublisher publisher;
    @Mock WebSocketSessionRegistry sessionRegistry;
    @InjectMocks ModerationService service;

    @Test
    void suspendAccount_with500CharNote_truncatesAdminLogNoteAndRevokesSessions() {
        Account user = new Account();
        user.setId(5L);
        user.setRole(AccountRole.USER);
        user.setStatus(AccountStatus.ACTIVE);
        when(accountRepository.findById(5L)).thenReturn(Optional.of(user));

        String longReason = "a".repeat(500);
        service.suspendAccount(admin, 5L, longReason, 30, 1L);

        assertEquals(AccountStatus.LOCKED, user.getStatus());
        assertEquals(1, user.getTokenVersion());
        verify(sessionRegistry).disconnectAccount(5L);

        ArgumentCaptor<AdminLog> cap = ArgumentCaptor.forClass(AdminLog.class);
        verify(adminLogRepository).save(cap.capture());
        assertTrue(cap.getValue().getNote().length() <= 500);
    }

    @Test
    void lockAccount_escalatesTemporarilySuspendedUser() {
        Account user = new Account();
        user.setId(5L);
        user.setRole(AccountRole.USER);
        user.setStatus(AccountStatus.LOCKED);
        user.setLockedUntil(LocalDateTime.now().plusDays(5));
        when(accountRepository.findById(5L)).thenReturn(Optional.of(user));

        service.lockAccount(admin, 5L, "Vi phạm nghiêm trọng", null);

        assertEquals(AccountStatus.LOCKED, user.getStatus());
        assertNull(user.getLockedUntil());
        assertEquals(1, user.getTokenVersion());
        verify(sessionRegistry).disconnectAccount(5L);
    }

    @Test
    void unhideComment_whenParentIsHidden_isRefused() {
        Comment child = new Comment();
        child.setId(20L);
        child.setPostId(100L);
        child.setParentId(10L);
        child.setStatus(CommentStatus.HIDDEN);
        Comment parent = new Comment();
        parent.setId(10L);
        parent.setPostId(100L);
        parent.setStatus(CommentStatus.HIDDEN);
        Post post = new Post();
        post.setId(100L);
        post.setStatus(PostStatus.VISIBLE);

        when(commentRepository.findPostIdById(20L)).thenReturn(Optional.of(100L));
        when(commentRepository.findById(20L)).thenReturn(Optional.of(child));
        when(postRepository.findById(100L)).thenReturn(Optional.of(post));
        when(commentRepository.findById(10L)).thenReturn(Optional.of(parent));

        AppException e = assertThrows(AppException.class, () -> service.unhideComment(admin, 20L, "ok"));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
    }

    @Test
    void hidePost_clearsPinnedAt() {
        Post post = new Post();
        post.setId(100L);
        post.setAuthorId(5L);
        post.setStatus(PostStatus.VISIBLE);
        post.setPinnedAt(LocalDateTime.now());
        when(postRepository.findById(100L)).thenReturn(Optional.of(post));

        service.hidePost(admin, 100L, "Vi phạm", null);

        assertEquals(PostStatus.HIDDEN, post.getStatus());
        assertNull(post.getPinnedAt());
    }

    @Test
    void unhideComment_onDeletedPost_isRefused() {
        Comment c = new Comment();
        c.setId(20L);
        c.setPostId(100L);
        c.setStatus(CommentStatus.HIDDEN);
        Post deleted = new Post();
        deleted.setId(100L);
        deleted.setStatus(PostStatus.DELETED);
        when(commentRepository.findPostIdById(20L)).thenReturn(Optional.of(100L));
        when(commentRepository.findById(20L)).thenReturn(Optional.of(c));
        when(postRepository.findById(100L)).thenReturn(Optional.of(deleted));

        AppException e = assertThrows(AppException.class, () -> service.unhideComment(admin, 20L, "ok"));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
    }
}
