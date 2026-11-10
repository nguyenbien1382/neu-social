package vn.neu.edu.social.chat.dto;

import jakarta.validation.constraints.NotNull;

public record OpenDirectRequest(@NotNull Long accountId) {}
