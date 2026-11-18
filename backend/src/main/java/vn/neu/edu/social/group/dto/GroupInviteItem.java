package vn.neu.edu.social.group.dto;

import java.time.LocalDateTime;

/** An invitation waiting for me; group.invitedBy says who sent it. */
public record GroupInviteItem(GroupResponse group, LocalDateTime invitedAt) {}
