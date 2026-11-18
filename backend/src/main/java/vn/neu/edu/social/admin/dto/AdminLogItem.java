package vn.neu.edu.social.admin.dto;

import vn.neu.edu.social.social.dto.UserCard;

import java.time.LocalDateTime;

public record AdminLogItem(Long id, UserCard admin, String action, String targetType, Long targetId,
                           Long reportId, String note, LocalDateTime createdAt) {}
