package vn.neu.edu.social.interaction.dto;

import jakarta.validation.constraints.Size;

public record CommentRequest(
        @Size(max = 2000) String content,       // emoji are plain Unicode text; may be empty if there is an image
        Long parentId,                          // null = comment on the post
        boolean anonymous,                      // only on posts inside a group
        Long imageFileId) {}                    // an IMAGE uploaded with POST /api/files; null = no image
