package vn.neu.edu.social.group.dto;

import jakarta.validation.constraints.NotNull;

public record TransferOwnerRequest(@NotNull Long accountId) {}
