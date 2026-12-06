package com.pulsecheck.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "pulsecheck.http-pool")
public record HttpPoolProperties(
        @Min(10)
        @Max(5000)
        int maxConnections,
        @Min(500)
        @Max(60000)
        long pendingAcquireTimeoutMs,
        @Min(1000)
        @Max(600000)
        long maxIdleTimeMs,
        @Min(5000)
        @Max(3600000)
        long maxLifeTimeMs,
        @Min(1000)
        @Max(300000)
        long evictInBackgroundMs
) {
}
