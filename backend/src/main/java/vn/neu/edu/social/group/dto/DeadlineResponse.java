package vn.neu.edu.social.group.dto;

import vn.neu.edu.social.social.dto.UserCard;

import java.time.LocalDateTime;

/** group is set in the "my deadlines" list across groups, null inside one group's page. */
public record DeadlineResponse(Long id, Long groupId, GroupRef group, String title, String description,
                               LocalDateTime dueAt, UserCard createdBy, boolean canDelete) {}
