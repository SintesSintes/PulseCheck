package com.pulsecheck.security;

import com.pulsecheck.entity.Role;

import java.time.Instant;
import java.util.Set;

/**
 * Verified claims extracted from a signed JWT access token.
 */
public record AccessTokenClaims(
        String jti,
        String userId,
        String email,
        Set<Role> roles,
        Instant issuedAt,
        Instant expiresAt
) {
    public AccessTokenClaims {
        roles = Set.copyOf(roles);
    }
}
