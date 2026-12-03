package vn.neu.edu.social.admin.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.admin.dto.CourseStatisticsResponse;
import vn.neu.edu.social.admin.dto.ModerationMeasure;
import vn.neu.edu.social.admin.dto.UserStatisticsResponse;
import vn.neu.edu.social.admin.dto.ViolationStatisticsResponse;
import vn.neu.edu.social.admin.repository.AdminReportStatsRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.profile.entity.Major;
import vn.neu.edu.social.profile.repository.MajorRepository;
import vn.neu.edu.social.report.entity.ReportReason;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Statistics reports of thesis section 3.5. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminStatisticsService {

    /** Caps the monthly series (one row per month). */
    private static final long MAX_PERIOD_YEARS = 20;

    /** Lower bound used when the violation report has no "from". */
    private static final LocalDateTime NO_LOWER_BOUND = LocalDate.of(1970, 1, 1).atStartOfDay();
    private static final LocalDate MIN_DATE = LocalDate.of(2000, 1, 1);

    /** Which admin-log actions count as which measure chosen in POST /admin/reports/{id}/handle. */
    private static final Map<String, ModerationMeasure> ACTION_TO_MEASURE = Map.of(
            "HIDE_POST", ModerationMeasure.HIDE_CONTENT,
            "HIDE_COMMENT", ModerationMeasure.HIDE_CONTENT,
            "HIDE_MESSAGE", ModerationMeasure.HIDE_CONTENT,
            "WARN_USER", ModerationMeasure.WARN_USER,
            "SUSPEND_ACCOUNT", ModerationMeasure.SUSPEND_ACCOUNT,
            "LOCK_ACCOUNT", ModerationMeasure.LOCK_ACCOUNT,
            "LOCK_GROUP", ModerationMeasure.LOCK_GROUP);

    private final AdminReportStatsRepository stats;
    private final MajorRepository majorRepository;

    // ---------- 3.5.1 ----------

    /** Missing from = since the first account; missing to = today. */
    public UserStatisticsResponse users(LocalDate from, LocalDate to, Long majorId) {
        String majorName = null;
        if (majorId != null) {
            majorName = majorRepository.findById(majorId).map(Major::getName)
                    .orElseThrow(() -> new AppException(HttpStatus.BAD_REQUEST, "Chuyên ngành không tồn tại"));
        }
        long major = majorId == null ? -1 : majorId;

        if (to == null) to = LocalDate.now();
        if (from == null) {
            String first = stats.firstUserDay(major);
            from = first == null ? to : LocalDate.parse(first);
            if (from.isAfter(to)) from = to;
        }
        validate(from, to);
        LocalDateTime start = from.atStartOfDay(), end = to.plusDays(1).atStartOfDay();

        AdminReportStatsRepository.UserTotalsRow t = stats.userTotals(start, end, major);
        List<UserStatisticsResponse.Monthly> monthly = stats.newUsersByMonth(start, end, major).stream()
                .map(m -> new UserStatisticsResponse.Monthly(m.getMonth(), n(m.getCount())))
                .toList();
        return new UserStatisticsResponse(from, to, majorId, majorName,
                n(t.getNewUsers()), n(t.getActiveUsers()), n(t.getLockedUsers()), n(t.getInactiveUsers()), monthly);
    }

    // ---------- 3.5.2 ----------

    public CourseStatisticsResponse courses() {
        return new CourseStatisticsResponse(stats.courseActivity().stream()
                .map(r -> new CourseStatisticsResponse.Item(r.getId(), r.getCode(), r.getName(),
                        n(r.getPostCount()), n(r.getDocumentCount()), n(r.getGroupCount()),
                        n(r.getInteractionCount())))
                .toList());
    }

    // ---------- 3.5.3 ----------

    /** Missing from = no lower bound; missing to = today. */
    public ViolationStatisticsResponse violations(LocalDate from, LocalDate to) {
        LocalDate effectiveTo = to == null ? LocalDate.now() : to;
        validateDateBound(effectiveTo);
        if (from != null) {
            validateDateBound(from);
            validate(from, effectiveTo);
        }
        LocalDateTime start = from == null ? NO_LOWER_BOUND : from.atStartOfDay();
        LocalDateTime end = effectiveTo.plusDays(1).atStartOfDay();

        AdminReportStatsRepository.ReportTotalsRow t = stats.reportTotals(start, end);

        Map<String, Long> byReason = new LinkedHashMap<>();
        for (ReportReason reason : ReportReason.values()) byReason.put(reason.name(), 0L);
        stats.reportsByReason(start, end)
                .forEach(r -> byReason.merge(r.getReason(), n(r.getTotal()), Long::sum));

        Map<String, Long> byMeasure = new LinkedHashMap<>();
        for (ModerationMeasure m : List.of(ModerationMeasure.HIDE_CONTENT, ModerationMeasure.WARN_USER,
                ModerationMeasure.SUSPEND_ACCOUNT, ModerationMeasure.LOCK_ACCOUNT, ModerationMeasure.LOCK_GROUP)) {
            byMeasure.put(m.name(), 0L);
        }
        stats.measuresByAction(start, end).forEach(a -> {
            ModerationMeasure m = ACTION_TO_MEASURE.get(a.getAction());
            if (m != null) byMeasure.merge(m.name(), n(a.getTotal()), Long::sum);
        });

        return new ViolationStatisticsResponse(from, to,
                n(t.getTotal()), n(t.getResolved()), n(t.getRejected()), n(t.getPending()),
                byReason, byMeasure);
    }

    // ---------- helpers ----------

    private void validateDateBound(LocalDate d) {
        LocalDate maxDate = LocalDate.now().plusYears(1);
        if (d.isBefore(MIN_DATE) || d.isAfter(maxDate)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Ngày nằm ngoài phạm vi hợp lệ");
        }
    }

    private void validate(LocalDate from, LocalDate to) {
        validateDateBound(from);
        validateDateBound(to);
        if (from.isAfter(to)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "\"Từ ngày\" phải trước hoặc bằng \"Đến ngày\"");
        }
        if (ChronoUnit.YEARS.between(from, to) >= MAX_PERIOD_YEARS) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Kỳ báo cáo tối đa " + MAX_PERIOD_YEARS + " năm");
        }
    }

    private static long n(Long v) {
        return v == null ? 0 : v;
    }
}
