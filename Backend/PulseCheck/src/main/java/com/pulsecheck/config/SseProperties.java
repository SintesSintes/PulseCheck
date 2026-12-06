package com.pulsecheck.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "pulsecheck.sse")
public record SseProperties(
        @Min(5)
        @Max(300)
        long heartbeatSeconds,
        @Min(1)
        @Max(10000)
        int maxSubscribers,
        @Min(10)
        @Max(300)
        long ticketExpirationSeconds
) {
}
