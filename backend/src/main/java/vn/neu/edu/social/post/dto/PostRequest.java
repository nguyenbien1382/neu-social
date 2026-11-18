package vn.neu.edu.social.post.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.neu.edu.social.post.entity.PostType;
import vn.neu.edu.social.post.entity.PostVisibility;

import java.util.List;

public record PostRequest(
        @Size(max = 10000) String content,
        @NotNull PostType postType,
        @NotNull PostVisibility visibility,
        Long courseId,
        @Size(max = 5) List<@NotNull Long> tagIds,
        @Size(max = 10) List<@NotNull Long> fileIds,
        boolean anonymous,                       // group posts only; ignored when editing
        @Valid PollRequest poll) {}              // optional, only when creating; ignored when editing
