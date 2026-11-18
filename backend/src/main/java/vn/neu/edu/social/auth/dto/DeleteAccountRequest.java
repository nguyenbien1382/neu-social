package vn.neu.edu.social.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** Deleting your account asks for the password again. */
public record DeleteAccountRequest(@NotBlank String password) {}
