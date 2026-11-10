package vn.neu.edu.social.auth.dto;

import jakarta.validation.constraints.*;

public record ActivateRequest(@NotBlank @Email String email, @NotBlank @Pattern(regexp = "\\d{6}") String code) {}
