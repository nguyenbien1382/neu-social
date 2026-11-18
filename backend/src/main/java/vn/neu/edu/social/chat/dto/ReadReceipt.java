package vn.neu.edu.social.chat.dto;

import vn.neu.edu.social.social.dto.UserCard;

import java.time.LocalDateTime;

/** How far another member has read: every message sent at or before lastReadAt is "seen" by them. */
public record ReadReceipt(UserCard user, LocalDateTime lastReadAt) {}
