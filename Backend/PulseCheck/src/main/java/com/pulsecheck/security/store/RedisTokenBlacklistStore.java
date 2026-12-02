package com.pulsecheck.security.store;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Reactive Redis implementation of {@link TokenBlacklistStore}.
 * Stores revoked {@code jti} keys only for the remaining lifetime of the JWT.
 */
@Component
@ConditionalOnProperty(name = "pulsecheck.infrastructure.token-store", havingValue = "redis")
@RequiredArgsConstructor
public class RedisTokenBlacklistStore implements TokenBlacklistStore {

    private static final String KEY_PREFIX = "auth:blacklist:jti:";
    private static final String REVOKED_MARKER = "1";

    private final ReactiveStringRedisTemplate redisTemplate;
    private final Clock clock;

    @Override
    public Mono<Void> blacklist(String jti, Instant expiresAt) {
        Duration remainingTtl = Duration.between(clock.instant(), expiresAt);
        if (remainingTtl.isZero() || remainingTtl.isNegative()) {
            return Mono.empty();
        }
        return redisTemplate.opsForValue()
                .set(buildKey(jti), REVOKED_MARKER, remainingTtl)
                .then();
    }

    @Override
    public Mono<Boolean> isBlacklisted(String jti) {
        return redisTemplate.hasKey(buildKey(jti));
    }

    private String buildKey(String jti) {
        return KEY_PREFIX + jti;
    }
}
