package com.pulsecheck.service;

import com.pulsecheck.dto.response.AuthResponse;

/**
 * Internal transport-agnostic bundle pairing the public {@link AuthResponse}
 * with the raw opaque refresh token destined for an HttpOnly cookie.
 */
public record AuthTokensBundle(
        AuthResponse response,
        String rawRefreshToken
) {
}
