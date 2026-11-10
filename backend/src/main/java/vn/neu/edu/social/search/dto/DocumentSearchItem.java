package vn.neu.edu.social.search.dto;

import vn.neu.edu.social.social.dto.UserCard;

import java.time.LocalDateTime;

/** uploader is UserCard.ANONYMOUS when the file is attached to an anonymous post. */
public record DocumentSearchItem(Long fileId, String originalName, Long size, String url,
                                 Long postId, UserCard uploader, LocalDateTime postedAt) {}
