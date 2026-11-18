package vn.neu.edu.social.admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record SuspendRequest(@Size(max = 500) String note, @Min(1) @Max(365) int days) {}
