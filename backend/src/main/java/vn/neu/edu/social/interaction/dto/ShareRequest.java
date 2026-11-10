package vn.neu.edu.social.interaction.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.neu.edu.social.post.entity.PostVisibility;

public record ShareRequest(
        @Size(max = 2000) String content,       // the message, optional
        @NotNull PostVisibility visibility,
        Long groupId) {}                         // null = my profile (Phase 6 enables groups)
