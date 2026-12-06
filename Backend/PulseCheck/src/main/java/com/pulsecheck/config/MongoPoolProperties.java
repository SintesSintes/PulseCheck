package com.pulsecheck.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "pulsecheck.mongo-pool")
public record MongoPoolProperties(
        @Min(1)
        @Max(500)
        int maxSize,
        @Min(0)
        @Max(100)
        int minSize,
        @Min(500)
        @Max(60000)
        long maxWaitTimeMs,
        @Min(1000)
        @Max(600000)
        long maxConnectionIdleTimeMs,
        @Min(500)
        @Max(60000)
        int connectTimeoutMs,
        @Min(500)
        @Max(60000)
        int readTimeoutMs
) {
}
