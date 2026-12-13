package vn.neu.edu.social.admin.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.admin.entity.AdminAction;
import vn.neu.edu.social.admin.entity.AdminLog;
import vn.neu.edu.social.admin.repository.AdminLogRepository;
import vn.neu.edu.social.auth.entity.Account;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.chat.entity.Message;
import vn.neu.edu.social.chat.repository.ConversationMemberRepository;
import vn.neu.edu.social.chat.repository.MessageRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.realtime.RealtimeEvent;
import vn.neu.edu.social.common.realtime.RealtimePublisher;
import vn.neu.edu.social.common.realtime.WebSocketSessionRegistry;

import java.time.LocalDateTime;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.group.entity.StudyGroup;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.interaction.entity.Comment;
import vn.neu.edu.social.interaction.entity.CommentStatus;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.report.dto.ReportTarget;
import vn.neu.edu.social.report.entity.ReportTargetType;
import vn.neu.edu.social.report.service.ReportTargetResolver;

@Service
@RequiredArgsConstructor
public class ModerationService {

    private final AccountRepository accountRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final StudyGroupRepository groupRepository;
    private final ReportTargetResolver resolver;
    private final AdminLogRepository adminLogRepository;
    private final NotificationService notificationService;
    private final MessageRepository messageRepository;
    private final ConversationMemberRepository conversationMemberRepository;
    private final RealtimePublisher publisher;
    private final WebSocketSessionRegistry sessionRegistry;

    // ---------- accounts ----------

    @Transactional
    public void lockAccount(AuthUser admin, Long accountId, String note, Long reportId) {
        Account a = requireUser(accountId);
        boolean suspended = a.getStatus() == AccountStatus.LOCKED && a.getLockedUntil() != null;
        if (a.getStatus() != AccountStatus.ACTIVE && !suspended) {
            throw bad("Chỉ khóa được tài khoản đang hoạt động hoặc đang tạm khóa");
        }
        String reason = requireNote(note);
        a.setStatus(AccountStatus.LOCKED);
        a.setLockedUntil(null);
        a.revokeTokens();
        sessionRegistry.disconnectAccount(accountId);
        notificationService.notify(accountId, null, NotificationType.WARNING, "USER", accountId,
                "Tài khoản của bạn đã bị khóa. Lý do: " + reason);
        log(admin, AdminAction.LOCK_ACCOUNT, "USER", accountId, reportId, reason);
    }

    /**
     * Temporary lock: the account cannot log in for `days` days, then SuspensionScheduler opens it again.
     * Suspending an already suspended account changes the end date.
     */
    @Transactional
    public void suspendAccount(AuthUser admin, Long accountId, String note, int days, Long reportId) {
        Account a = requireUser(accountId);
        boolean suspended = a.getStatus() == AccountStatus.LOCKED && a.getLockedUntil() != null;
        if (a.getStatus() != AccountStatus.ACTIVE && !suspended) {
            throw bad("Chỉ tạm khóa được tài khoản đang hoạt động");
        }
        if (days < 1 || days > 365) throw bad("Số ngày tạm khóa phải từ 1 đến 365");
        String reason = requireNote(note);
        a.setStatus(AccountStatus.LOCKED);
        a.setLockedUntil(LocalDateTime.now().plusDays(days));
        a.revokeTokens();
        sessionRegistry.disconnectAccount(accountId);
        // Kept for when they come back (a locked account cannot read notifications in the meantime)
        notificationService.notify(accountId, null, NotificationType.WARNING, "USER", accountId,
                "Tài khoản của bạn đã bị tạm khóa " + days + " ngày. Lý do: " + reason);
        log(admin, AdminAction.SUSPEND_ACCOUNT, "USER", accountId, reportId, days + " ngày: " + reason);
    }

    @Transactional
    public void unlockAccount(AuthUser admin, Long accountId, String note) {
        Account a = requireUser(accountId);
        if (a.getStatus() != AccountStatus.LOCKED) throw bad("Tài khoản không ở trạng thái bị khóa");
        a.setStatus(AccountStatus.ACTIVE);
        a.setLockedUntil(null);
        log(admin, AdminAction.UNLOCK_ACCOUNT, "USER", accountId, null, note);
    }

    // ---------- chat messages ----------

    /** Everyone in the conversation sees "Tin nhắn đã bị quản trị viên ẩn" instead of the message. */
    @Transactional
    public void hideMessage(AuthUser admin, Long messageId, String note, Long reportId) {
        Message m = messageRepository.findById(messageId).orElseThrow(() -> notFound("Tin nhắn không tồn tại"));
        if (m.isHidden()) throw bad("Tin nhắn đã bị ẩn");
        if (m.isRecalled()) throw bad("Tin nhắn đã bị thu hồi");
        String reason = requireNote(note);
        m.setHiddenAt(LocalDateTime.now());
        m.setPinnedAt(null);
        m.setPinnedBy(null);
        notificationService.notify(m.getSenderId(), null, NotificationType.WARNING, "CONVERSATION", m.getConversationId(),
                "Tin nhắn của bạn đã bị ẩn do vi phạm quy định. Lý do: " + reason);
        publisher.publish(conversationMemberRepository.findAccountIds(m.getConversationId()),
                RealtimeEvent.message(m.getConversationId()));
        log(admin, AdminAction.HIDE_MESSAGE, "MESSAGE", messageId, reportId, reason);
    }

    @Transactional
    public void unhideMessage(AuthUser admin, Long messageId, String note) {
        Message m = messageRepository.findById(messageId).orElseThrow(() -> notFound("Tin nhắn không tồn tại"));
        if (!m.isHidden()) throw bad("Tin nhắn không ở trạng thái bị ẩn");
        m.setHiddenAt(null);
        publisher.publish(conversationMemberRepository.findAccountIds(m.getConversationId()),
                RealtimeEvent.message(m.getConversationId()));
        log(admin, AdminAction.UNHIDE_MESSAGE, "MESSAGE", messageId, null, note);
    }

    @Transactional
    public void warnUser(AuthUser admin, Long accountId, String note, Long reportId) {
        Account a = requireUser(accountId);
        if (a.getStatus() == AccountStatus.DELETED || a.getStatus() == AccountStatus.INACTIVE) {
            throw bad("Không thể cảnh cáo tài khoản chưa kích hoạt hoặc đã xóa");
        }
        String reason = requireNote(note);
        notificationService.notify(accountId, null, NotificationType.WARNING, "USER", accountId,
                "Cảnh cáo từ quản trị viên: " + reason);
        log(admin, AdminAction.WARN_USER, "USER", accountId, reportId, reason);
    }

    // ---------- posts ----------

    @Transactional
    public void hidePost(AuthUser admin, Long postId, String note, Long reportId) {
        Post p = postRepository.findById(postId).orElseThrow(() -> notFound("Bài viết không tồn tại"));
        if (p.getStatus() != PostStatus.VISIBLE) throw bad("Bài viết không ở trạng thái hiển thị");
        String reason = requireNote(note);
        p.setStatus(PostStatus.HIDDEN);
        p.setPinnedAt(null);
        notificationService.notify(p.getAuthorId(), null, NotificationType.WARNING, "POST", postId,
                "Bài viết của bạn đã bị ẩn do vi phạm quy định. Lý do: " + reason);
        log(admin, AdminAction.HIDE_POST, "POST", postId, reportId, reason);
    }

    @Transactional
    public void unhidePost(AuthUser admin, Long postId, String note) {
        Post p = postRepository.findById(postId).orElseThrow(() -> notFound("Bài viết không tồn tại"));
        if (p.getStatus() != PostStatus.HIDDEN) throw bad("Bài viết không ở trạng thái bị ẩn");
        if (p.getGroupId() != null && groupRepository.findById(p.getGroupId())
                .filter(g -> g.getStatus() != GroupStatus.DELETED).isEmpty()) {
            throw bad("Không thể khôi phục bài viết trong nhóm đã bị xóa");
        }
        p.setStatus(PostStatus.VISIBLE);
        log(admin, AdminAction.UNHIDE_POST, "POST", postId, null, note);
    }

    // ---------- comments ----------

    @Transactional
    public void hideComment(AuthUser admin, Long commentId, String note, Long reportId) {
        long postId = commentRepository.findPostIdById(commentId)
                .orElseThrow(() -> notFound("Bình luận không tồn tại"));
        commentRepository.lockPostComments(postId);
        Comment c = commentRepository.findById(commentId)
                .orElseThrow(() -> notFound("Bình luận không tồn tại"));
        if (c.getStatus() != CommentStatus.VISIBLE) throw bad("Bình luận không ở trạng thái hiển thị");
        String reason = requireNote(note);
        c.setStatus(CommentStatus.HIDDEN);
        c.setCascadeHidden(false);
        // Cascade-hide VISIBLE descendants and mark them so unhiding never resurrects independently hidden replies
        commentRepository.cascadeHideDescendants(commentId);
        notificationService.notify(c.getAuthorId(), null, NotificationType.WARNING, "POST", c.getPostId(),
                "Bình luận của bạn đã bị ẩn do vi phạm quy định. Lý do: " + reason);
        log(admin, AdminAction.HIDE_COMMENT, "COMMENT", commentId, reportId, reason);
    }

    @Transactional
    public void unhideComment(AuthUser admin, Long commentId, String note) {
        long postId = commentRepository.findPostIdById(commentId)
                .orElseThrow(() -> notFound("Bình luận không tồn tại"));
        commentRepository.lockPostComments(postId);
        Comment c = commentRepository.findById(commentId)
                .orElseThrow(() -> notFound("Bình luận không tồn tại"));
        if (c.getStatus() != CommentStatus.HIDDEN) throw bad("Bình luận không ở trạng thái bị ẩn");
        Post post = postRepository.findById(c.getPostId())
                .filter(p -> p.getStatus() != PostStatus.DELETED)
                .orElseThrow(() -> bad("Không thể khôi phục bình luận của bài viết đã bị xóa"));
        if (post.getGroupId() != null && groupRepository.findById(post.getGroupId())
                .filter(g -> g.getStatus() != GroupStatus.DELETED).isEmpty()) {
            throw bad("Không thể khôi phục bình luận trong nhóm đã bị xóa");
        }
        if (c.getParentId() != null) {
            boolean parentVisible = commentRepository.findById(c.getParentId())
                    .filter(p -> p.getStatus() == CommentStatus.VISIBLE).isPresent();
            if (!parentVisible) {
                throw bad("Không thể khôi phục bình luận khi bình luận cha đang bị ẩn hoặc đã xóa");
            }
        }
        c.setStatus(CommentStatus.VISIBLE);
        c.setCascadeHidden(false);
        commentRepository.restoreCascadeHiddenDescendants(commentId);
        log(admin, AdminAction.UNHIDE_COMMENT, "COMMENT", commentId, null, note);
    }

    // ---------- groups ----------

    @Transactional
    public void lockGroup(AuthUser admin, Long groupId, String note, Long reportId) {
        StudyGroup g = groupRepository.findById(groupId).orElseThrow(() -> notFound("Nhóm không tồn tại"));
        if (g.getStatus() != GroupStatus.ACTIVE) throw bad("Chỉ khóa được nhóm đang hoạt động");
        String reason = requireNote(note);
        Long ownerId = resolver.resolve(ReportTargetType.GROUP, groupId).map(ReportTarget::ownerId).orElse(null);
        g.setStatus(GroupStatus.LOCKED);
        if (ownerId != null) {
            notificationService.notify(ownerId, null, NotificationType.WARNING, "GROUP", groupId,
                    "Nhóm \"" + g.getName() + "\" đã bị khóa do vi phạm quy định. Lý do: " + reason);
        }
        log(admin, AdminAction.LOCK_GROUP, "GROUP", groupId, reportId, reason);
    }

    @Transactional
    public void unlockGroup(AuthUser admin, Long groupId, String note) {
        StudyGroup g = groupRepository.findById(groupId).orElseThrow(() -> notFound("Nhóm không tồn tại"));
        if (g.getStatus() != GroupStatus.LOCKED) throw bad("Nhóm không ở trạng thái bị khóa");
        g.setStatus(GroupStatus.ACTIVE);
        log(admin, AdminAction.UNLOCK_GROUP, "GROUP", groupId, null, note);
    }

    // ---------- shared ----------

    /** Every action writes one row, in the same transaction as the change itself (decision 1). */
    public void log(AuthUser admin, AdminAction action, String targetType, Long targetId,
                    Long reportId, String note) {
        String clean = (note == null || note.isBlank()) ? null : note.trim();
        if (clean != null && clean.length() > 500) {
            clean = clean.substring(0, 500);
        }
        adminLogRepository.save(new AdminLog(admin.id(), action, targetType, targetId, reportId, clean));
    }

    private Account requireUser(Long accountId) {
        Account a = accountRepository.findById(accountId)
                .orElseThrow(() -> notFound("Tài khoản không tồn tại"));
        if (a.getRole() != AccountRole.USER) throw bad("Không thể xử lý tài khoản quản trị");   // decision 10
        return a;
    }

    private String requireNote(String note) {
        if (note == null || note.isBlank()) throw bad("Hãy nhập lý do xử lý");
        return note.trim();
    }

    private AppException bad(String message) {
        return new AppException(HttpStatus.BAD_REQUEST, message);
    }

    private AppException notFound(String message) {
        return new AppException(HttpStatus.NOT_FOUND, message);
    }
}
