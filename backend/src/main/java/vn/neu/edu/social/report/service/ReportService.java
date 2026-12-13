package vn.neu.edu.social.report.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.chat.entity.Message;
import vn.neu.edu.social.chat.entity.MessageHiddenId;
import vn.neu.edu.social.chat.repository.MessageHiddenRepository;
import vn.neu.edu.social.chat.service.ChatAccess;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.interaction.entity.Comment;
import vn.neu.edu.social.interaction.entity.CommentStatus;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.post.service.PostAccessPolicy;
import vn.neu.edu.social.report.dto.ReportRequest;
import vn.neu.edu.social.report.dto.ReportTarget;
import vn.neu.edu.social.report.dto.ReportedContentResponse;
import vn.neu.edu.social.report.entity.Report;
import vn.neu.edu.social.report.entity.ReportReason;
import vn.neu.edu.social.report.entity.ReportStatus;
import vn.neu.edu.social.report.entity.ReportTargetType;
import vn.neu.edu.social.report.repository.ReportRepository;
import vn.neu.edu.social.social.service.SocialGuard;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final ReportRepository reportRepository;
    private final ReportTargetResolver resolver;
    private final SocialGuard socialGuard;
    private final PostRepository postRepository;
    private final PostAccessPolicy postAccessPolicy;
    private final CommentRepository commentRepository;
    private final StudyGroupRepository groupRepository;
    private final AccountRepository accountRepository;
    private final ChatAccess chatAccess;
    private final MessageHiddenRepository messageHiddenRepository;

    @Transactional
    public void create(AuthUser me, ReportRequest req) {
        socialGuard.requireActive(me.id());

        String description = (req.description() == null || req.description().isBlank())
                ? null : req.description().trim();
        if (req.reason() == ReportReason.OTHER && description == null) {
            throw bad("Vui lòng mô tả lý do báo cáo");
        }

        // The reporter must be able to see what they report
        ReportTarget target = requireReportable(me, req.targetType(), req.targetId());
        if (me.id().equals(target.ownerId())) {
            throw bad("Bạn không thể báo cáo nội dung của chính mình");
        }
        if (reportRepository.existsByReporterIdAndTargetTypeAndTargetIdAndStatus(
                me.id(), req.targetType(), req.targetId(), ReportStatus.PENDING)) {
            throw new AppException(HttpStatus.CONFLICT,
                    "Bạn đã báo cáo nội dung này và báo cáo đang chờ xử lý");
        }

        Report r = new Report();
        r.setReporterId(me.id());
        r.setTargetType(req.targetType());
        r.setTargetId(req.targetId());
        r.setReason(req.reason());
        r.setDescription(description);
        String snap = target.preview();
        r.setTargetPreview(snap != null && snap.length() > 500 ? snap.substring(0, 500) : snap);
        reportRepository.save(r);
    }

    /**
     * Returns the immutable snapshot captured when the report was submitted, so reporters never gain
     * access to future edits after being removed/blocked or read recalled/deleted content.
     */
    @Transactional(readOnly = true)
    public ReportedContentResponse reportedContent(AuthUser me, Long reportId) {
        Report r = reportRepository.findById(reportId)
                .filter(x -> x.getReporterId().equals(me.id()))     // someone else's report looks like a missing one
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Báo cáo không tồn tại"));
        var live = resolver.resolve(r.getTargetType(), r.getTargetId());
        String state = live.map(ReportTarget::state).orElse("MISSING");
        String preview;
        if (r.getTargetPreview() != null) {
            preview = r.getTargetPreview();
        } else if (live.isEmpty() || "DELETED".equals(state) || "RECALLED".equals(state)
                || !canStillViewLegacyTarget(me, r.getTargetType(), r.getTargetId())) {
            preview = "[Nội dung không còn tồn tại]";
        } else {
            preview = live.get().preview();
        }
        return new ReportedContentResponse(r.getId(), r.getTargetType().name(), preview,
                state, r.getStatus().name(), r.getCreatedAt());
    }

    private boolean canStillViewLegacyTarget(AuthUser me, ReportTargetType type, Long id) {
        try {
            requireReportable(me, type, id);
            return true;
        } catch (AppException e) {
            return false;
        }
    }

    private ReportTarget requireReportable(AuthUser me, ReportTargetType type, Long id) {
        switch (type) {
            case POST -> postRepository.findById(id)
                    .filter(p -> p.getStatus() == PostStatus.VISIBLE && postAccessPolicy.canView(me, p))
                    .orElseThrow(this::notFound);
            case COMMENT -> {
                Comment c = commentRepository.findById(id)
                        .filter(x -> isCommentChainVisible(x, me.id()))
                        .orElseThrow(this::notFound);
                postRepository.findById(c.getPostId())
                        .filter(p -> p.getStatus() == PostStatus.VISIBLE && postAccessPolicy.canView(me, p))
                        .orElseThrow(this::notFound);
            }
            case GROUP -> groupRepository.findById(id)
                    .filter(g -> g.getStatus() == GroupStatus.ACTIVE)
                    .orElseThrow(this::notFound);
            case USER -> accountRepository.findById(id)
                    .filter(a -> a.getStatus() == AccountStatus.ACTIVE && a.getRole() == AccountRole.USER)
                    .filter(a -> !socialGuard.hasBlocked(id, me.id()))
                    .orElseThrow(this::notFound);
            case MESSAGE -> {
                Message m = chatAccess.requireMessage(id, me.id());
                if (m.isGone() || messageHiddenRepository.existsById(new MessageHiddenId(id, me.id()))) {
                    throw notFound();
                }
            }
        }
        return resolver.resolve(type, id).orElseThrow(this::notFound);
    }

    private boolean isCommentChainVisible(Comment c, Long viewerId) {
        Comment cur = c;
        for (int hop = 0; hop < 3 && cur != null; hop++) {
            if (cur.getStatus() != CommentStatus.VISIBLE
                    || !socialGuard.isActive(cur.getAuthorId())
                    || (!cur.isAnonymous() && socialGuard.isBlocked(viewerId, cur.getAuthorId()))) {
                return false;
            }
            if (cur.getParentId() == null) return true;
            cur = commentRepository.findById(cur.getParentId()).orElse(null);
        }
        return false;
    }

    private AppException notFound() {
        return new AppException(HttpStatus.NOT_FOUND, "Nội dung bị báo cáo không tồn tại");
    }

    private AppException bad(String message) {
        return new AppException(HttpStatus.BAD_REQUEST, message);
    }
}
