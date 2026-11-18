package vn.neu.edu.social.admin.dto;

import java.time.LocalDateTime;

public record AdminAccountItem(Long id, String fullName, String email, String studentCode,
                               String avatarUrl, String status, LocalDateTime createdAt) {}
