package com.pulsecheck.security;

import com.pulsecheck.entity.Role;

import java.util.Set;

/**
 * Immutable principal representing an authenticated user in the reactive security context.
 */
public record AuthenticatedUser(
        String userId,
        String email,
        Set<Role> roles
) {
    public AuthenticatedUser {
        roles = Set.copyOf(roles);
    }
}
