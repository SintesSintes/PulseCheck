package com.pulsecheck.security.store;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

@Component
@ConditionalOnProperty(name = "pulsecheck.infrastructure.token-store", havingValue = "none", matchIfMissing = true)
@RequiredArgsConstructor
public class InMemoryRateLimiterStore implements RateLimiterStore {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private final Clock clock;
    private final ConcurrentHashMap<String, WindowBucket> buckets = new ConcurrentHashMap<>();

    @Override
    public Mono<RateLimitDecision> tryConsume(String bucketKey, int maxRequests, Duration window) {
        return Mono.fromSupplier(() -> {
            Instant now = clock.instant();
            evictExpiredIfNeeded(now);

            AtomicReference<RateLimitDecision> decisionRef = new AtomicReference<>();
            buckets.compute(bucketKey, (key, existing) -> {
                if (existing == null || !existing.expiresAt().isAfter(now)) {
                    Instant expiresAt = now.plus(window);
                    int remaining = Math.max(0, maxRequests - 1);
                    long retryAfterSeconds = Math.max(1L, window.toSeconds());
                    decisionRef.set(new RateLimitDecision(true, maxRequests, remaining, retryAfterSeconds));
                    return new WindowBucket(1, expiresAt);
                }

                long remainingMillis = Math.max(1L, Duration.between(now, existing.expiresAt()).toMillis());
                long retryAfterSeconds = Math.max(1L, (remainingMillis + 999L) / 1000L);

                if (existing.count() >= maxRequests) {
                    decisionRef.set(new RateLimitDecision(false, maxRequests, 0, retryAfterSeconds));
                    return existing;
                }

                int nextCount = existing.count() + 1;
                int remaining = Math.max(0, maxRequests - nextCount);
                decisionRef.set(new RateLimitDecision(true, maxRequests, remaining, retryAfterSeconds));
                return new WindowBucket(nextCount, existing.expiresAt());
            });

            return decisionRef.get();
        });
    }

    private void evictExpiredIfNeeded(Instant now) {
        if (buckets.size() > CLEANUP_THRESHOLD) {
            buckets.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
        }
    }

    private record WindowBucket(int count, Instant expiresAt) {
    }
}
