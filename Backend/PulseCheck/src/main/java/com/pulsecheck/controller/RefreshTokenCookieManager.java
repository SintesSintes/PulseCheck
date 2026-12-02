package com.pulsecheck.controller;

import com.pulsecheck.config.AuthCookieProperties;
import com.pulsecheck.config.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpCookie;
import org.springframework.http.ResponseCookie;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Encapsulates creation, extraction, and expiration of the HttpOnly refresh token cookie.
 */
@Component
@RequiredArgsConstructor
public class RefreshTokenCookieManager {

    private final AuthCookieProperties cookieProperties;
    private final JwtProperties jwtProperties;

    public ResponseCookie createRefreshCookie(String rawRefreshToken) {
        return ResponseCookie.from(cookieProperties.name(), rawRefreshToken)
                .httpOnly(true)
                .secure(cookieProperties.secure())
                .sameSite(cookieProperties.sameSite())
                .path(cookieProperties.path())
                .maxAge(Duration.ofSeconds(jwtProperties.refreshExpirationSeconds()))
                .build();
    }

    public ResponseCookie clearRefreshCookie() {
        return ResponseCookie.from(cookieProperties.name(), "")
                .httpOnly(true)
                .secure(cookieProperties.secure())
                .sameSite(cookieProperties.sameSite())
                .path(cookieProperties.path())
                .maxAge(Duration.ZERO)
                .build();
    }

    public String extractRefreshToken(ServerHttpRequest request) {
        HttpCookie cookie = request.getCookies().getFirst(cookieProperties.name());
        return cookie != null ? cookie.getValue() : null;
    }
}
