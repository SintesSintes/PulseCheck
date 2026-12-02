package com.pulsecheck.security.store;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisTokenBlacklistStoreTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-02T04:00:00Z");

    @Mock
    private ReactiveStringRedisTemplate redisTemplate;

    @Mock
    private ReactiveValueOperations<String, String> valueOperations;

    private RedisTokenBlacklistStore store;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        store = new RedisTokenBlacklistStore(redisTemplate, clock);
    }

    @Test
    void shouldStoreJtiWithExactRemainingTtl() {
        Instant expiresAt = FIXED_NOW.plusSeconds(420);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.set("auth:blacklist:jti:abc-123", "1", Duration.ofSeconds(420)))
                .thenReturn(Mono.just(true));

        StepVerifier.create(store.blacklist("abc-123", expiresAt))
                .verifyComplete();

        verify(valueOperations).set("auth:blacklist:jti:abc-123", "1", Duration.ofSeconds(420));
    }

    @Test
    void shouldSkipRedisWriteWhenTokenAlreadyExpired() {
        StepVerifier.create(store.blacklist("expired-jti", FIXED_NOW))
                .verifyComplete();

        verifyNoInteractions(redisTemplate);
    }
}
