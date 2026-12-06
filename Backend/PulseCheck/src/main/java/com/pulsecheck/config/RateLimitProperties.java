package com.pulsecheck.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "pulsecheck.rate-limit")
public record RateLimitProperties(
        boolean enabled,
        @Min(1)
        @Max(3600)
        long windowSeconds,
        @Min(1)
        @Max(10000)
        int authMaxRequests,
        @Min(1)
        @Max(10000)
        int streamTicketMaxRequests,
        @Min(1)
        @Max(100000)
        int apiMaxRequests
) {
}
