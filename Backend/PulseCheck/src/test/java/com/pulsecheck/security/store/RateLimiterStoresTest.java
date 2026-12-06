package com.pulsecheck.security.store;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

class RateLimiterStoresTest {

    @Test
    void inMemoryStoreShouldAllowWithinLimitBlockExcessAndResetAfterWindowExpires() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-06T12:00:00Z"));
        InMemoryRateLimiterStore store = new InMemoryRateLimiterStore(clock);
        Duration window = Duration.ofSeconds(60);

        StepVerifier.create(store.tryConsume("auth:127.0.0.1", 2, window))
                .assertNext(d -> {
                    assertThat(d.allowed()).isTrue();
                    assertThat(d.limit()).isEqualTo(2);
                    assertThat(d.remaining()).isEqualTo(1);
                    assertThat(d.retryAfterSeconds()).isEqualTo(60L);
                })
                .verifyComplete();

        clock.advanceSeconds(15);

        StepVerifier.create(store.tryConsume("auth:127.0.0.1", 2, window))
                .assertNext(d -> {
                    assertThat(d.allowed()).isTrue();
                    assertThat(d.remaining()).isZero();
                    assertThat(d.retryAfterSeconds()).isEqualTo(45L);
                })
                .verifyComplete();

        StepVerifier.create(store.tryConsume("auth:127.0.0.1", 2, window))
                .assertNext(d -> {
                    assertThat(d.allowed()).isFalse();
                    assertThat(d.remaining()).isZero();
                    assertThat(d.retryAfterSeconds()).isEqualTo(45L);
                })
                .verifyComplete();

        clock.advanceSeconds(45);

        StepVerifier.create(store.tryConsume("auth:127.0.0.1", 2, window))
                .assertNext(d -> {
                    assertThat(d.allowed()).isTrue();
                    assertThat(d.remaining()).isEqualTo(1);
                })
                .verifyComplete();
    }

    @Test
    @SuppressWarnings("unchecked")
    void redisStoreShouldExecuteAtomicLuaScriptAndEnforceLimit() {
        ReactiveStringRedisTemplate redisTemplate = Mockito.mock(ReactiveStringRedisTemplate.class);
        RedisRateLimiterStore store = new RedisRateLimiterStore(redisTemplate);

        when(redisTemplate.execute(any(RedisScript.class), anyList(), anyList()))
                .thenReturn(Flux.just(List.of(3L, 42_500L)))
                .thenReturn(Flux.just(List.of(4L, 42_100L)));

        StepVerifier.create(store.tryConsume("auth:10.0.0.1", 3, Duration.ofSeconds(60)))
                .assertNext(d -> {
                    assertThat(d.allowed()).isTrue();
                    assertThat(d.remaining()).isZero();
                    assertThat(d.retryAfterSeconds()).isEqualTo(43L);
                })
                .verifyComplete();

        StepVerifier.create(store.tryConsume("auth:10.0.0.1", 3, Duration.ofSeconds(60)))
                .assertNext(d -> {
                    assertThat(d.allowed()).isFalse();
                    assertThat(d.remaining()).isZero();
                    assertThat(d.retryAfterSeconds()).isEqualTo(43L);
                })
                .verifyComplete();
    }

    @Test
    @SuppressWarnings("unchecked")
    void redisStoreShouldFailOpenWhenRedisIsUnreachable() {
        ReactiveStringRedisTemplate redisTemplate = Mockito.mock(ReactiveStringRedisTemplate.class);
        RedisRateLimiterStore store = new RedisRateLimiterStore(redisTemplate);

        when(redisTemplate.execute(any(RedisScript.class), anyList(), anyList()))
                .thenReturn(Flux.error(new RuntimeException("Redis connection refused")));

        StepVerifier.create(store.tryConsume("api:10.0.0.1", 120, Duration.ofSeconds(60)))
                .assertNext(d -> {
                    assertThat(d.allowed()).isTrue();
                    assertThat(d.limit()).isEqualTo(120);
                })
                .verifyComplete();
    }

    private static final class MutableClock extends Clock {

        private final AtomicReference<Instant> current;

        private MutableClock(Instant initial) {
            this.current = new AtomicReference<>(initial);
        }

        void advanceSeconds(long seconds) {
            current.updateAndGet(instant -> instant.plusSeconds(seconds));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current.get();
        }
    }
}
