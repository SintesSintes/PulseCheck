package com.pulsecheck.security;

import java.time.Instant;

/**
 * Value object containing an issued JWT access token and its metadata.
 */
public record IssuedAccessToken(
        String token,
        String jti,
        Instant expiresAt,
        long expiresInSeconds
) {
}
