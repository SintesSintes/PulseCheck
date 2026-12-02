package com.pulsecheck.security.store;

import com.pulsecheck.entity.Role;

import java.time.Instant;
import java.util.Set;

/**
 * Persisted refresh session metadata stored hashed in Redis.
 */
public record RefreshSession(
        String userId,
        String email,
        Set<Role> roles,
        Instant expiresAt
) {
    public RefreshSession {
        roles = Set.copyOf(roles);
    }
}
