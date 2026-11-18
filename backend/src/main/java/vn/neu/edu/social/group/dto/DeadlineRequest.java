package vn.neu.edu.social.group.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record DeadlineRequest(@NotBlank @Size(max = 200) String title,
                              @Size(max = 2000) String description,
                              @NotNull LocalDateTime dueAt) {}
