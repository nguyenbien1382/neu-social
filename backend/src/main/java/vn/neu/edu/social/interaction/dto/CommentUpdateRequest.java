package vn.neu.edu.social.interaction.dto;

import jakarta.validation.constraints.Size;

/** Edits the text only; the image stays as it was. Text may be empty if the comment has an image. */
public record CommentUpdateRequest(@Size(max = 2000) String content) {}
