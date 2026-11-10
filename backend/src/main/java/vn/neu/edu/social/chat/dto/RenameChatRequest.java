package vn.neu.edu.social.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RenameChatRequest(@NotBlank @Size(max = 150) String name) {}
