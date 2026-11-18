package vn.neu.edu.social.admin.dto;

import vn.neu.edu.social.social.dto.UserCard;

import java.time.LocalDateTime;

public record AdminReportItem(Long id, String targetType, Long targetId, String reason,
                              String description, String status,
                              UserCard reporter, UserCard accused,
                              String preview, String targetState, Long linkId,
                              long pendingOnTarget,
                              String note, UserCard handler,
                              LocalDateTime createdAt, LocalDateTime handledAt) {}
