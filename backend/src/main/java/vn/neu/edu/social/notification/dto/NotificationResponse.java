package vn.neu.edu.social.notification.dto;

import vn.neu.edu.social.social.dto.UserCard;

import java.time.LocalDateTime;

public record NotificationResponse(Long id, String type, String targetType, Long targetId,
                                   String content, boolean read, LocalDateTime createdAt,
                                   UserCard actor) {}
