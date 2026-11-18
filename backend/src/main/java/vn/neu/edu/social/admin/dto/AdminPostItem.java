package vn.neu.edu.social.admin.dto;

import vn.neu.edu.social.social.dto.UserCard;

import java.time.LocalDateTime;

/** One row of the admin post table. The author is always the real one, even for anonymous posts. */
public record AdminPostItem(Long id, String excerpt, String postType, boolean anonymous,
                            UserCard author, Long groupId, String groupName, String status,
                            long pendingReports, LocalDateTime createdAt) {}
