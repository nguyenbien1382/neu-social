package vn.neu.edu.social.admin.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import vn.neu.edu.social.admin.dto.HandleReportRequest;
import vn.neu.edu.social.admin.dto.ModerationMeasure;
import vn.neu.edu.social.admin.dto.ReportDecision;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.report.dto.ReportTarget;
import vn.neu.edu.social.report.entity.Report;
import vn.neu.edu.social.report.entity.ReportReason;
import vn.neu.edu.social.report.entity.ReportStatus;
import vn.neu.edu.social.report.entity.ReportTargetType;
import vn.neu.edu.social.report.repository.ReportRepository;
import vn.neu.edu.social.report.service.ReportTargetResolver;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Admin: handling a report. */
@ExtendWith(MockitoExtension.class)
class ReportHandlingServiceTest {

    private static final Long POST_ID = 10L;
    private static final Long POST_AUTHOR = 2L;

    private final AuthUser admin = new AuthUser(99L, "admin@neusocial.local", AccountRole.ADMIN);

    @Mock ReportRepository reportRepository;
    @Mock ReportTargetResolver resolver;
    @Mock ModerationService moderation;
    @Mock NotificationService notificationService;
    @InjectMocks ReportHandlingService service;

    private Report report(Long id, Long reporterId) {
        Report r = new Report();
        r.setId(id);
        r.setReporterId(reporterId);
        r.setTargetType(ReportTargetType.POST);
        r.setTargetId(POST_ID);
        r.setReason(ReportReason.SPAM);
        return r;
    }

    private void stubReport(Report r) {
        when(reportRepository.findTargetRefById(r.getId())).thenReturn(Optional.of(new ReportRepository.TargetRef() {
            @Override public ReportTargetType getTargetType() { return r.getTargetType(); }
            @Override public Long getTargetId() { return r.getTargetId(); }
        }));
        when(reportRepository.findById(r.getId())).thenReturn(Optional.of(r));
    }

    private ReportTarget postIn(String state) {
        return new ReportTarget(ReportTargetType.POST, POST_ID, POST_AUTHOR, "spam", state, POST_ID);
    }

    @Test
    void reject_withMeasures_isRefused() {
        stubReport(report(1L, 5L));
        HandleReportRequest request = new HandleReportRequest(
                ReportDecision.REJECT, List.of(ModerationMeasure.WARN_USER), null);

        AppException e = assertThrows(AppException.class, () -> service.handle(admin, 1L, request));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
        verifyNoInteractions(moderation);
    }

    @Test
    void resolve_withoutAnyMeasure_isRefused() {
        stubReport(report(1L, 5L));
        HandleReportRequest request = new HandleReportRequest(ReportDecision.RESOLVE, List.of(), "Lý do");

        AppException e = assertThrows(AppException.class, () -> service.handle(admin, 1L, request));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
    }

    @Test
    void handledReport_cannotBeHandledAgain() {
        Report done = report(1L, 5L);
        done.setStatus(ReportStatus.RESOLVED);
        stubReport(done);
        HandleReportRequest request = new HandleReportRequest(ReportDecision.REJECT, null, null);

        AppException e = assertThrows(AppException.class, () -> service.handle(admin, 1L, request));

        assertEquals(HttpStatus.CONFLICT, e.getStatus());
    }

    @Test
    void resolve_appliesTheMeasures_andClosesEveryPendingReportOnTheSameTarget() {
        Report first = report(1L, 5L);
        Report second = report(2L, 6L);
        stubReport(first);
        // Resolved once before the measures, once after: hidePost really hides it, so the second
        // look sees HIDDEN and the reporters' notifications point at the report, not the post
        ReportTarget hidden = postIn("HIDDEN");
        when(resolver.resolve(ReportTargetType.POST, POST_ID))
                .thenReturn(Optional.of(postIn("VISIBLE")), Optional.of(hidden));
        when(resolver.isDirectlyOpenable(hidden)).thenReturn(false);
        when(reportRepository.findByTargetTypeAndTargetIdAndStatus(
                ReportTargetType.POST, POST_ID, ReportStatus.PENDING)).thenReturn(List.of(first, second));

        service.handle(admin, 1L, new HandleReportRequest(ReportDecision.RESOLVE,
                List.of(ModerationMeasure.HIDE_CONTENT, ModerationMeasure.WARN_USER), "Quảng cáo"));

        verify(moderation).hidePost(admin, POST_ID, "Quảng cáo", 1L);
        verify(moderation).warnUser(admin, POST_AUTHOR, "Quảng cáo", 1L);
        assertEquals(ReportStatus.RESOLVED, first.getStatus());
        assertEquals(ReportStatus.RESOLVED, second.getStatus());
        assertEquals(admin.id(), second.getHandlerId());
        // Each reporter gets their OWN report id so GET /api/reports/{id}/content succeeds
        verify(notificationService).notify(eq(5L), isNull(), eq(NotificationType.REPORT_RESULT),
                eq("REPORT"), eq(1L), anyString());
        verify(notificationService).notify(eq(6L), isNull(), eq(NotificationType.REPORT_RESULT),
                eq("REPORT"), eq(2L), anyString());
    }

    @Test
    void resolve_withNullMeasureElement_isRefused() {
        stubReport(report(1L, 5L));
        HandleReportRequest request = new HandleReportRequest(
                ReportDecision.RESOLVE, java.util.Arrays.asList((ModerationMeasure) null), "Lý do");

        AppException e = assertThrows(AppException.class, () -> service.handle(admin, 1L, request));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
        verifyNoInteractions(moderation);
    }

    @Test
    void resolve_withOnlyAWarning_letsTheReporterOpenThePostFromTheNotification() {
        Report first = report(1L, 5L);
        stubReport(first);
        ReportTarget visible = postIn("VISIBLE");
        when(resolver.resolve(ReportTargetType.POST, POST_ID)).thenReturn(Optional.of(visible));
        when(resolver.isDirectlyOpenable(visible)).thenReturn(true);
        when(reportRepository.findByTargetTypeAndTargetIdAndStatus(
                ReportTargetType.POST, POST_ID, ReportStatus.PENDING)).thenReturn(List.of(first));

        service.handle(admin, 1L, new HandleReportRequest(ReportDecision.RESOLVE,
                List.of(ModerationMeasure.WARN_USER), "Nhắc nhở"));

        verify(moderation, never()).hidePost(any(), any(), any(), any());
        verify(notificationService).notify(eq(5L), isNull(), eq(NotificationType.REPORT_RESULT),
                eq("POST"), eq(POST_ID), anyString());
    }
}
