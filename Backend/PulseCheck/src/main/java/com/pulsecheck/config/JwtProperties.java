package com.pulsecheck.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "pulsecheck.security.jwt")
public record JwtProperties(
                @NotBlank @Size(min = 32, message = "JWT secret must be at least 32 characters (256 bits)") String secret,
                @NotBlank String issuer,
                @Min(60) long accessExpirationSeconds,
                @Min(300) long refreshExpirationSeconds) {
}
