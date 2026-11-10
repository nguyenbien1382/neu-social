package vn.neu.edu.social.search.dto;

import vn.neu.edu.social.social.dto.UserCard;

public record UserSearchItem(UserCard user, boolean friend) {}
