package vn.neu.edu.social.chat.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AddMembersRequest(@NotEmpty @Size(max = 50) List<@NotNull Long> memberIds) {}
