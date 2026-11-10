package vn.neu.edu.social.auth.dto;

import vn.neu.edu.social.auth.entity.AccountRole;

public record UserResponse(Long id, String email, String role, String fullName, String avatarUrl) {}