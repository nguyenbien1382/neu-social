package vn.neu.edu.social.report.dto;

import vn.neu.edu.social.report.entity.ReportTargetType;

/**
 * ownerId = the account responsible for the target (author, group owner, the user, the sender)
 * preview = text shown to the admin
 * state   = current status of the target, e.g. VISIBLE, HIDDEN, ACTIVE, LOCKED
 * linkId  = id of the page to open: the post for a comment, null for a message
 */
public record ReportTarget(ReportTargetType type, Long id, Long ownerId, String preview,
                           String state, Long linkId) {}
