package vn.neu.edu.social.search.dto;

import vn.neu.edu.social.group.dto.GroupRef;
import vn.neu.edu.social.social.dto.UserCard;

import java.util.List;

public record SuggestResponse(List<String> keywords, List<UserCard> users, List<GroupRef> groups) {}
