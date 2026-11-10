package vn.neu.edu.social.search.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SaveKeywordRequest(@NotBlank @Size(max = 255) String keyword) {}
