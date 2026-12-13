package vn.neu.edu.social.admin.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.admin.dto.HandleReportRequest;
import vn.neu.edu.social.admin.dto.ModerationMeasure;
import vn.neu.edu.social.admin.dto.ReportDecision;
import vn.neu.edu.social.admin.entity.AdminAction;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.report.dto.ReportTarget;
import vn.neu.edu.social.report.entity.Report;
import vn.neu.edu.social.report.entity.ReportStatus;
import vn.neu.edu.social.report.entity.ReportTargetType;
import vn.neu.edu.social.report.repository.ReportRepository;
import vn.neu.edu.social.report.service.ReportTargetResolver;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ReportHandlingService {

    private static final Map<ReportTargetType, String> LABELS = Map.of(
            ReportTargetType.POST, "một bài viết",
            ReportTargetType.COMMENT, "một bình luận",
            ReportTargetType.GROUP, "một nhóm",
            ReportTargetType.USER, "một tài khoản",
            ReportTargetType.MESSAGE, "một tin nhắn");

    private final ReportRepository reportRepository;
    private final ReportTargetResolver resolver;
    private final ModerationService moderation;
    private final NotificationService notificationService;

    /** If any measure fails, the exception rolls back the whole transaction: a report is never half handled. */
    @Transactional
    public void handle(AuthUser admin, Long reportId, HandleReportRequest req) {
        // Load only (targetType, targetId) before locking so the Report entity is not cached stale in L1
        ReportRepository.TargetRef ref = reportRepository.findTargetRefById(reportId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Báo cáo không tồn tại"));
        // Serialize concurrent admins handling reports for the same target
        reportRepository.lockTarget(ref.getTargetType().name(), ref.getTargetId());
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Báo cáo không tồn tại"));
        if (report.getStatus() != ReportStatus.PENDING) {
            throw new AppException(HttpStatus.CONFLICT, "Báo cáo này đã được xử lý");
        }
        String note = (req.note() == null || req.note().isBlank()) ? null : req.note().trim();
        Set<ModerationMeasure> measures = EnumSet.noneOf(ModerationMeasure.class);
        if (req.measures() != null) {
            if (req.measures().stream().anyMatch(Objects::isNull)) {
                throw bad("Hình thức xử lý không hợp lệ");
            }
            measures.addAll(req.measures());
        }

        // ---------- not a violation ----------
        if (req.decision() == ReportDecision.REJECT) {
            if (!measures.isEmpty()) throw bad("Báo cáo bị bác bỏ thì không kèm hình thức xử lý");
            close(report, admin, ReportStatus.REJECTED, note);
            moderation.log(admin, AdminAction.REJECT_REPORT, "REPORT", reportId, reportId, note);
            Optional<Pointer> targetLink = liveTargetPointer(report.getTargetType(), report.getTargetId());
            notifyReporter(report, "đã được xem xét: chưa phát hiện vi phạm.",
                    targetLink.orElse(new Pointer("REPORT", report.getId())));
            return;
        }

        // ---------- violation: apply the chosen measures ----------
        if (measures.isEmpty()) throw bad("Hãy chọn ít nhất một hình thức xử lý");
        if (note == null) throw bad("Hãy nhập lý do xử lý");
        if (measures.contains(ModerationMeasure.SUSPEND_ACCOUNT) && measures.contains(ModerationMeasure.LOCK_ACCOUNT)) {
            throw bad("Chỉ chọn một trong hai: tạm khóa hoặc khóa tài khoản");
        }
        if (measures.contains(ModerationMeasure.SUSPEND_ACCOUNT) && req.suspendDays() == null) {
            throw bad("Hãy nhập số ngày tạm khóa");
        }
        ReportTarget target = resolver.resolve(report.getTargetType(), report.getTargetId())
                .orElseThrow(() -> bad("Đối tượng bị báo cáo không còn tồn tại, hãy bác bỏ báo cáo"));

        for (ModerationMeasure measure : measures) {            // EnumSet keeps the enum's order
            switch (measure) {
                case HIDE_CONTENT -> {
                    switch (target.type()) {
                        case POST -> moderation.hidePost(admin, target.id(), note, reportId);
                        case COMMENT -> moderation.hideComment(admin, target.id(), note, reportId);
                        case MESSAGE -> moderation.hideMessage(admin, target.id(), note, reportId);
                        default -> throw bad("Chỉ ẩn được bài viết, bình luận hoặc tin nhắn");
                    }
                }
                case LOCK_GROUP -> {
                    if (target.type() != ReportTargetType.GROUP) throw bad("Đối tượng bị báo cáo không phải nhóm");
                    moderation.lockGroup(admin, target.id(), note, reportId);
                }
                case WARN_USER -> moderation.warnUser(admin, target.ownerId(), note, reportId);
                case SUSPEND_ACCOUNT -> moderation.suspendAccount(admin, target.ownerId(), note, req.suspendDays(), reportId);
                case LOCK_ACCOUNT -> moderation.lockAccount(admin, target.ownerId(), note, reportId);
            }
        }

        // Close this report and every other pending report on the same target (decision 2)
        List<Report> pending = reportRepository.findByTargetTypeAndTargetIdAndStatus(
                report.getTargetType(), report.getTargetId(), ReportStatus.PENDING);
        if (pending.isEmpty()) {
            throw new AppException(HttpStatus.CONFLICT, "Báo cáo này đã được xử lý");
        }
        Optional<Pointer> targetLink = liveTargetPointer(report.getTargetType(), report.getTargetId());
        for (Report r : pending) {
            close(r, admin, ReportStatus.RESOLVED, note);
            // Each reporter gets their own report id when the target is no longer openable directly
            Pointer pointer = targetLink.orElseGet(() -> new Pointer("REPORT", r.getId()));
            notifyReporter(r, "đã được xử lý: nội dung vi phạm đã bị xử lý theo quy định.", pointer);
        }
        moderation.log(admin, AdminAction.RESOLVE_REPORT, "REPORT", reportId, reportId, note);
    }

    private void close(Report r, AuthUser admin, ReportStatus status, String note) {
        r.setStatus(status);
        r.setHandlerId(admin.id());
        r.setNote(note);
        r.setHandledAt(LocalDateTime.now());
    }

    /** What a REPORT_RESULT notification opens when clicked. */
    private record Pointer(String type, Long id) {}

    /**
     * Returns a direct link pointer when the target is still viewable after handling (rejected, or
     * just a warning). Empty when hidden, locked, or a message — callers then point to each reporter's
     * own report id.
     */
    private Optional<Pointer> liveTargetPointer(ReportTargetType type, Long targetId) {
        return resolver.resolve(type, targetId)
                .filter(resolver::isDirectlyOpenable)
                .flatMap(t -> switch (t.type()) {
                    case POST, COMMENT -> Optional.of(new Pointer("POST", t.linkId()));
                    case GROUP -> Optional.of(new Pointer("GROUP", t.linkId()));
                    case USER -> Optional.of(new Pointer("USER", t.linkId()));
                    case MESSAGE -> Optional.empty();
                });
    }

    private void notifyReporter(Report r, String result, Pointer pointer) {
        notificationService.notify(r.getReporterId(), null, NotificationType.REPORT_RESULT,
                pointer.type(), pointer.id(),
                "Báo cáo của bạn về " + LABELS.get(r.getTargetType()) + " " + result);
    }

    private AppException bad(String message) {
        return new AppException(HttpStatus.BAD_REQUEST, message);
    }
}
