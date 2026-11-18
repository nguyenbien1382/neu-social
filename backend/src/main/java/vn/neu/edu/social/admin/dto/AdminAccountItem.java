package vn.neu.edu.social.admin.dto;

import java.time.LocalDateTime;

/** lockedUntil is set for a temporary suspension (status LOCKED), null for a permanent lock. */
public record AdminAccountItem(Long id, String fullName, String email, String studentCode,
                               String avatarUrl, String status, LocalDateTime createdAt,
                               LocalDateTime lockedUntil) {}
