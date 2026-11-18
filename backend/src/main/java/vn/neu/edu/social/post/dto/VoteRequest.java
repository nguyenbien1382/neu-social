package vn.neu.edu.social.post.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** The options I pick; an empty list takes my vote back. */
public record VoteRequest(@NotNull @Size(max = 10) List<@NotNull Long> optionIds) {}
