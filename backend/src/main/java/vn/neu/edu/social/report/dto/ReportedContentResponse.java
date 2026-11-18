package vn.neu.edu.social.report.dto;

import java.time.LocalDateTime;

/**
 * What the reporter gets to see of the thing they reported, even after it was hidden or locked.
 * No owner on purpose: anonymous posts must not reveal their author through a report.
 *
 * state = current status of the target (VISIBLE, HIDDEN, ACTIVE, LOCKED, ...) or MISSING.
 */
public record ReportedContentResponse(Long reportId, String targetType, String preview,
                                      String state, String reportStatus, LocalDateTime reportedAt) {}
