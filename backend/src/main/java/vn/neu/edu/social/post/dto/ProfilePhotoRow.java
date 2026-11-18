package vn.neu.edu.social.post.dto;

import vn.neu.edu.social.file.entity.StoredFile;

import java.time.LocalDateTime;

/** Query row behind {@link ProfilePhoto}. */
public record ProfilePhotoRow(StoredFile file, Long postId, LocalDateTime postedAt) {}
