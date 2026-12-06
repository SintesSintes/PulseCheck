package com.pulsecheck.security.store;

import reactor.core.publisher.Mono;

import java.time.Duration;

public interface RateLimiterStore {

    Mono<RateLimitDecision> tryConsume(String bucketKey, int maxRequests, Duration window);
}
