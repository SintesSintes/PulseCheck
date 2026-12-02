package com.pulsecheck.config;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Immutable configuration properties for one-time password reset tokens and email delivery.
 */
@Validated
@ConfigurationProperties(prefix = "pulsecheck.security.password-reset")
public record PasswordResetProperties(
        @Min(60)
        long expirationSeconds,
        @NotBlank
        String frontendResetUrl,
        @NotBlank @Email
        String mailFrom
) {
}
