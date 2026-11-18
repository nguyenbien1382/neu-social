package vn.neu.edu.social.group.dto;

import vn.neu.edu.social.social.dto.UserCard;

/** A friend in the "Mời bạn bè" dialog. status: CAN_INVITE, MEMBER, PENDING, INVITED, BANNED or NOT_FRIEND. */
public record InviteCandidate(UserCard user, String status) {}
