package vn.neu.edu.social.admin.dto;

import java.time.LocalDate;
import java.util.Map;

/**
 * Report 3.5.3, over the reports received in [from, to] (null = no bound on that side).
 * byReason has every ReportReason as a key; byMeasure has every ModerationMeasure as a key
 * (HIDE_CONTENT, LOCK_GROUP, WARN_USER, LOCK_ACCOUNT). Zero counts are included.
 */
public record ViolationStatisticsResponse(LocalDate from, LocalDate to,
                                          long total, long resolved, long rejected, long pending,
                                          Map<String, Long> byReason, Map<String, Long> byMeasure) {}
