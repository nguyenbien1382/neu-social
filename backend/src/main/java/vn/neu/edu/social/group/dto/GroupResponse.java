package vn.neu.edu.social.group.dto;

import vn.neu.edu.social.profile.dto.LookupItem;
import vn.neu.edu.social.social.dto.UserCard;

import java.time.LocalDateTime;

public record GroupResponse(
        Long id,
        String name,
        String description,
        String avatarUrl,
        String privacy,
        boolean requiresApproval,
        String status,
        LookupItem course,
        LookupItem major,
        Short cohort,
        long memberCount,
        long pendingCount,                      // only filled for the owner and moderators
        UserCard owner,
        LocalDateTime createdAt,
        String myStatus,                        // NONE, INVITED, PENDING, JOINED
        String myRole,                          // OWNER, MODERATOR, MEMBER, or null
        boolean canViewContent,
        boolean canModerate,                    // owner or moderator: requests, members, pins, deadlines
        UserCard invitedBy) {}                  // INVITED only: who invited me
