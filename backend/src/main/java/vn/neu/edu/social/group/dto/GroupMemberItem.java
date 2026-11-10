package vn.neu.edu.social.group.dto;

import vn.neu.edu.social.social.dto.UserCard;

import java.time.LocalDateTime;

public record GroupMemberItem(UserCard user, String role, LocalDateTime joinedAt) {}
