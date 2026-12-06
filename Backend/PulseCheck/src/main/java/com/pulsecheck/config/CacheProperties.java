package com.pulsecheck.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "pulsecheck.cache")
public record CacheProperties(
        boolean enabled,
        @Min(1)
        @Max(3600)
        long monitorsTtlSeconds,
        @Min(1)
        @Max(3600)
        long historyTtlSeconds
) {
}
