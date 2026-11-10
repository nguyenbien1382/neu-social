package vn.neu.edu.social.social.dto;

public record UserCard(Long id, String fullName, String avatarUrl) {

    /** Shown in place of the author of an anonymous post or comment: no id, so nothing to link to. */
    public static final UserCard ANONYMOUS = new UserCard(null, "Ẩn danh", null);
}
