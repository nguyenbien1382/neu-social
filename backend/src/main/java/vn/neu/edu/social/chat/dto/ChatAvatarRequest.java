package vn.neu.edu.social.chat.dto;

/** A group chat's picture: an IMAGE uploaded with POST /api/files, or null to go back to the members' avatars. */
public record ChatAvatarRequest(Long avatarFileId) {}
