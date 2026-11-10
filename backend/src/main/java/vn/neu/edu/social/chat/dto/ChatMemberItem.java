package vn.neu.edu.social.chat.dto;

import vn.neu.edu.social.social.dto.UserCard;

public record ChatMemberItem(UserCard user, String role) {}
