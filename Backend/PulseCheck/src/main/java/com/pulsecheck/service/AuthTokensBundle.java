package com.pulsecheck.service;

import com.pulsecheck.dto.response.AuthResponse;


public record AuthTokensBundle(
        AuthResponse response,
        String rawRefreshToken
) {
}
