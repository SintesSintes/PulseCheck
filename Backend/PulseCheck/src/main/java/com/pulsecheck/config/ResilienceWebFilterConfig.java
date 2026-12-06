package com.pulsecheck.config;

import com.pulsecheck.security.ConcurrencyLimitWebFilter;
import com.pulsecheck.security.RateLimitWebFilter;
import com.pulsecheck.security.store.RateLimiterStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;

@Configuration
public class ResilienceWebFilterConfig {

    @Bean
    public ConcurrencyLimitWebFilter concurrencyLimitWebFilter(
            ConcurrencyProperties concurrencyProperties,
            ObjectMapper objectMapper,
            Clock clock) {
        return new ConcurrencyLimitWebFilter(concurrencyProperties, objectMapper, clock);
    }

    @Bean
    public RateLimitWebFilter rateLimitWebFilter(
            RateLimiterStore rateLimiterStore,
            RateLimitProperties rateLimitProperties,
            ObjectMapper objectMapper,
            Clock clock) {
        return new RateLimitWebFilter(rateLimiterStore, rateLimitProperties, objectMapper, clock);
    }
}
