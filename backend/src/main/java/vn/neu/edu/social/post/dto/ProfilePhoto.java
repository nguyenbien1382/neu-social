package vn.neu.edu.social.post.dto;

import vn.neu.edu.social.file.dto.FileResponse;

import java.time.LocalDateTime;

/** One image on a user's "Photos" tab: the image and the post it was attached to. */
public record ProfilePhoto(FileResponse image, Long postId, LocalDateTime postedAt) {}
