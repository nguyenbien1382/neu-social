package vn.neu.edu.social.chat.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ForwardRequest(@NotEmpty @Size(max = 20) List<@NotNull Long> conversationIds) {}
