package vn.neu.edu.social.social.dto;

/** A person the user may know. reason is a short text such as "3 bạn chung" or "Cùng lớp". */
public record PersonSuggestion(UserCard user, long mutualFriends, String reason) {}
