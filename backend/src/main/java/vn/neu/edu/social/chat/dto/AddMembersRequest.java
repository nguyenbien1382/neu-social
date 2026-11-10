package vn.neu.edu.social.chat.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record AddMembersRequest(@NotEmpty List<Long> memberIds) {}
