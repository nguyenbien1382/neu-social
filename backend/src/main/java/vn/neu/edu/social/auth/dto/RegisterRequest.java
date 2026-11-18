package vn.neu.edu.social.auth.dto;

import jakarta.validation.constraints.*;

public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 100) String fullName,
        @Size(max = 20) String studentCode,
        Long majorId,                         // optional
        @Min(1) @Max(99) Short cohort) {}     // optional, same range as UpdateProfileRequest
