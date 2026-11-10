package vn.neu.edu.social.group.dto;

import vn.neu.edu.social.social.dto.UserCard;

import java.time.LocalDateTime;

public record GroupDocumentItem(Long fileId, String originalName, Long size,
                                Long postId, UserCard uploader, boolean anonymous, LocalDateTime postedAt) {}
