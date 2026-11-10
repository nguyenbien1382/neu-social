package vn.neu.edu.social.auth.dto;

import jakarta.validation.constraints.*;

public record EmailRequest(@NotBlank @Email String email) {}
