package vn.neu.edu.social.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateGroupChatRequest(@NotBlank @Size(max = 150) String name,
                                     @NotEmpty List<Long> memberIds) {}
