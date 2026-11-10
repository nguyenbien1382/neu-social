package vn.neu.edu.social.auth.dto;

public record AuthResponse(String accessToken, String refreshToken, UserResponse user) {}
