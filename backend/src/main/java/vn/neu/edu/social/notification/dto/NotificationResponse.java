package vn.neu.edu.social.notification.dto;

import vn.neu.edu.social.social.dto.UserCard;

import java.time.LocalDateTime;

/**
 * actorCount: how many people this notification stands for; the client shows "actor và N người khác"
 * when it is above 1. postId: the post to open, also filled for COMMENT targets (a liked comment).
 */
public record NotificationResponse(Long id, String type, String targetType, Long targetId,
                                   String content, boolean read, LocalDateTime createdAt,
                                   UserCard actor, int actorCount, Long postId) {}
