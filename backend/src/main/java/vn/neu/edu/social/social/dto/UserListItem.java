package vn.neu.edu.social.social.dto;

import java.time.LocalDateTime;

public record UserListItem(UserCard user, LocalDateTime since) {}
