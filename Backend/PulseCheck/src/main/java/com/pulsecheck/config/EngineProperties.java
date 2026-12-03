package com.pulsecheck.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "pulsecheck.engine")
public record EngineProperties(
        boolean enabled,
        boolean allowPrivateNetworks,
        @Min(500)
        @Max(60000)
        long schedulerTickMs,
        @Min(1)
        @Max(200)
        int maxConcurrency,
        @Min(500)
        @Max(30000)
        long defaultTimeoutMs
) {
}
