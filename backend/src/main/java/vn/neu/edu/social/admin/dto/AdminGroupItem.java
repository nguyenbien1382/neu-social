package vn.neu.edu.social.admin.dto;

import java.time.LocalDateTime;

public record AdminGroupItem(Long id, String name, String privacy, String status,
                             LocalDateTime createdAt) {}
