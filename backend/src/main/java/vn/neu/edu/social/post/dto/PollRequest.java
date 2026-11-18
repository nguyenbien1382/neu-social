package vn.neu.edu.social.post.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/** A poll added when the post is created. closesAt null = no end. */
public record PollRequest(
        @NotNull @Size(min = 2, max = 10) List<@NotBlank @Size(max = 200) String> options,
        boolean multipleChoice,
        LocalDateTime closesAt) {}
