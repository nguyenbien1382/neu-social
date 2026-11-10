package vn.neu.edu.social.group.dto;

import java.time.LocalDateTime;

/** One attachment row from PostRepository.findGroupDocuments (internal; never sent to the client). */
public record GroupDocumentRow(Long fileId, String originalName, Long size,
                               Long postId, Long authorId, LocalDateTime postedAt,
                               boolean anonymous) {}
