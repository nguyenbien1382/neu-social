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
import vn.neu.edu.social.common.AppException;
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

    // ---------- accounts ----------

    @Transactional
    public void lockAccount(AuthUser admin, Long accountId, String note, Long reportId) {
        Account a = requireUser(accountId);
        if (a.getStatus() != AccountStatus.ACTIVE) throw bad("Chỉ khóa được tài khoản đang hoạt động");
        a.setStatus(AccountStatus.LOCKED);
        log(admin, AdminAction.LOCK_ACCOUNT, "USER", accountId, reportId, requireNote(note));
    }

    @Transactional
    public void unlockAccount(AuthUser admin, Long accountId, String note) {
        Account a = requireUser(accountId);
        if (a.getStatus() != AccountStatus.LOCKED) throw bad("Tài khoản không ở trạng thái bị khóa");
        a.setStatus(AccountStatus.ACTIVE);
        log(admin, AdminAction.UNLOCK_ACCOUNT, "USER", accountId, null, note);
    }

    @Transactional
    public void warnUser(AuthUser admin, Long accountId, String note, Long reportId) {
        requireUser(accountId);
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
        notificationService.notify(p.getAuthorId(), null, NotificationType.WARNING, "POST", postId,
                "Bài viết của bạn đã bị ẩn do vi phạm quy định. Lý do: " + reason);
        log(admin, AdminAction.HIDE_POST, "POST", postId, reportId, reason);
    }

    @Transactional
    public void unhidePost(AuthUser admin, Long postId, String note) {
        Post p = postRepository.findById(postId).orElseThrow(() -> notFound("Bài viết không tồn tại"));
        if (p.getStatus() != PostStatus.HIDDEN) throw bad("Bài viết không ở trạng thái bị ẩn");
        p.setStatus(PostStatus.VISIBLE);
        log(admin, AdminAction.UNHIDE_POST, "POST", postId, null, note);
    }

    // ---------- comments ----------

    @Transactional
    public void hideComment(AuthUser admin, Long commentId, String note, Long reportId) {
        Comment c = commentRepository.findById(commentId)
                .orElseThrow(() -> notFound("Bình luận không tồn tại"));
        if (c.getStatus() != CommentStatus.VISIBLE) throw bad("Bình luận không ở trạng thái hiển thị");
        String reason = requireNote(note);
        c.setStatus(CommentStatus.HIDDEN);
        // The whole reply subtree goes with it, at any level: otherwise its replies stay VISIBLE,
        // still count in the post's commentCount, and can no longer be reached.
        commentRepository.moveDescendants(commentId, CommentStatus.VISIBLE, CommentStatus.HIDDEN);
        notificationService.notify(c.getAuthorId(), null, NotificationType.WARNING, "POST", c.getPostId(),
                "Bình luận của bạn đã bị ẩn do vi phạm quy định. Lý do: " + reason);
        log(admin, AdminAction.HIDE_COMMENT, "COMMENT", commentId, reportId, reason);
    }

    @Transactional
    public void unhideComment(AuthUser admin, Long commentId, String note) {
        Comment c = commentRepository.findById(commentId)
                .orElseThrow(() -> notFound("Bình luận không tồn tại"));
        if (c.getStatus() != CommentStatus.HIDDEN) throw bad("Bình luận không ở trạng thái bị ẩn");
        c.setStatus(CommentStatus.VISIBLE);
        commentRepository.moveDescendants(commentId, CommentStatus.HIDDEN, CommentStatus.VISIBLE);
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
