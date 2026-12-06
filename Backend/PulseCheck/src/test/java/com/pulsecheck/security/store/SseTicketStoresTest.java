package com.pulsecheck.security.store;

import com.pulsecheck.config.SseProperties;
import com.pulsecheck.entity.Role;
import com.pulsecheck.exception.InvalidTokenException;
import com.pulsecheck.security.AuthenticatedUser;
import com.pulsecheck.util.SecureRandomTokenGenerator;
import com.pulsecheck.util.Sha256TokenHasher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SseTicketStoresTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-06T03:00:00Z");

    @Mock
    private ReactiveStringRedisTemplate redisTemplate;

    @Mock
    private ReactiveValueOperations<String, String> valueOperations;

    @Test
    void inMemoryStoreShouldIssueAndConsumeTicketOnceAndRejectExpired() {
        SseProperties sseProps = new SseProperties(30L, 100, 30L);
        AtomicReference<Instant> currentInstant = new AtomicReference<>(FIXED_NOW);
        Clock mutableClock = new Clock() {
            @Override
            public java.time.ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return currentInstant.get();
            }
        };

        InMemorySseTicketStore store = new InMemorySseTicketStore(
                new SecureRandomTokenGenerator(),
                new Sha256TokenHasher(),
                sseProps,
                mutableClock
        );
        AuthenticatedUser user = new AuthenticatedUser("u-1", "pablo@pulsecheck.io", Set.of(Role.ROLE_USER));

        String ticket = store.createTicket(user).block();
        assertThat(ticket).isNotBlank();

        StepVerifier.create(store.consumeTicket(ticket))
                .expectNext(user)
                .verifyComplete();

        StepVerifier.create(store.consumeTicket(ticket))
                .expectError(InvalidTokenException.class)
                .verify();

        String expiredTicket = store.createTicket(user).block();
        currentInstant.set(FIXED_NOW.plusSeconds(31));

        StepVerifier.create(store.consumeTicket(expiredTicket))
                .expectError(InvalidTokenException.class)
                .verify();
    }

    @Test
    void redisStoreShouldPersistHashedTicketWithTtlAndConsumeAtomically() {
        SseProperties sseProps = new SseProperties(30L, 100, 30L);
        Sha256TokenHasher hasher = new Sha256TokenHasher();
        ObjectMapper objectMapper = JsonMapper.builder().build();
        RedisSseTicketStore store = new RedisSseTicketStore(
                redisTemplate,
                () -> "raw-ticket-123",
                hasher,
                sseProps,
                objectMapper
        );
        AuthenticatedUser user = new AuthenticatedUser("u-1", "pablo@pulsecheck.io", Set.of(Role.ROLE_USER));
        String expectedKey = "auth:sse-ticket:" + hasher.hash("raw-ticket-123");
        String serializedUser = objectMapper.writeValueAsString(user);

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.set(eq(expectedKey), eq(serializedUser), eq(Duration.ofSeconds(30))))
                .thenReturn(Mono.just(true));
        when(valueOperations.getAndDelete(expectedKey))
                .thenReturn(Mono.just(serializedUser))
                .thenReturn(Mono.empty());

        StepVerifier.create(store.createTicket(user))
                .expectNext("raw-ticket-123")
                .verifyComplete();

        StepVerifier.create(store.consumeTicket("raw-ticket-123"))
                .expectNext(user)
                .verifyComplete();

        StepVerifier.create(store.consumeTicket("raw-ticket-123"))
                .expectError(InvalidTokenException.class)
                .verify();
    }
}
