package vn.neu.edu.social.group;

public interface GroupAccessChecker {
    /** May this account see posts inside this group? */
    boolean canViewGroupContent(Long accountId, Long groupId);

    /** May this account post (or share) into this group? */
    boolean canPostInGroup(Long accountId, Long groupId);

    /** Is the group ACTIVE and PUBLIC? (posts there may be shared) */
    boolean isPublicGroup(Long groupId);

    /** Is this account a joined OWNER of the group? */
    boolean isOwner(Long accountId, Long groupId);

    /** Is this account a joined OWNER or MODERATOR of the group (may remove posts and comments there)? */
    boolean isModerator(Long accountId, Long groupId);

    /** True when the group does not exist or has been permanently deleted (gone even for admins). */
    boolean isDeletedGroup(Long groupId);
}
