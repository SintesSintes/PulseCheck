package com.pulsecheck.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Immutable configuration properties for the HttpOnly refresh token cookie.
 */
@Validated
@ConfigurationProperties(prefix = "pulsecheck.security.cookie")
public record AuthCookieProperties(
        @NotBlank
        String name,
        boolean secure,
        @NotBlank @Pattern(regexp = "Strict|Lax|None", message = "sameSite must be Strict, Lax, or None")
        String sameSite,
        @NotBlank
        String path
) {
}
