package vn.neu.edu.social.post.dto;

import jakarta.validation.constraints.NotNull;

public record AcceptAnswerRequest(@NotNull Long commentId) {}
