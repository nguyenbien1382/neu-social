package vn.neu.edu.social.group.entity;

/** MODERATOR: a co-admin chosen by the owner. Manages members, requests, posts, announcements and deadlines. */
public enum GroupRole {
    OWNER, MODERATOR, MEMBER;

    public boolean canModerate() { return this == OWNER || this == MODERATOR; }
}
