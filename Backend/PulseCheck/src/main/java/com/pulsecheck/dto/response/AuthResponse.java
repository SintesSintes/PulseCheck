package com.pulsecheck.dto.response;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UserResponse user) {
    private static final String BEARER_TYPE = "Bearer";

    public static AuthResponse bearer(String accessToken, long expiresInSeconds, UserResponse user) {
        return new AuthResponse(accessToken, BEARER_TYPE, expiresInSeconds, user);
    }
}
