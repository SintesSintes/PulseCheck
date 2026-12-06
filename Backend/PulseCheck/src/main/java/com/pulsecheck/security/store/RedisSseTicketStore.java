package com.pulsecheck.security.store;

import com.pulsecheck.config.SseProperties;
import com.pulsecheck.exception.InvalidTokenException;
import com.pulsecheck.security.AuthenticatedUser;
import com.pulsecheck.util.TokenGenerator;
import com.pulsecheck.util.TokenHasher;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;

@Component
@ConditionalOnProperty(name = "pulsecheck.infrastructure.token-store", havingValue = "redis")
@RequiredArgsConstructor
public class RedisSseTicketStore implements SseTicketStore {

    private static final String KEY_PREFIX = "auth:sse-ticket:";

    private final ReactiveStringRedisTemplate redisTemplate;
    private final TokenGenerator tokenGenerator;
    private final TokenHasher tokenHasher;
    private final SseProperties sseProperties;
    private final ObjectMapper objectMapper;

    @Override
    public Mono<String> createTicket(AuthenticatedUser user) {
        String rawTicket = tokenGenerator.generateUrlSafeToken();
        String ticketHash = tokenHasher.hash(rawTicket);
        Duration ttl = Duration.ofSeconds(sseProperties.ticketExpirationSeconds());
        String payload = objectMapper.writeValueAsString(user);

        return redisTemplate.opsForValue()
                .set(buildKey(ticketHash), payload, ttl)
                .thenReturn(rawTicket);
    }

    @Override
    public Mono<AuthenticatedUser> consumeTicket(String rawTicket) {
        if (rawTicket == null || rawTicket.isBlank()) {
            return Mono.error(new InvalidTokenException("El ticket de stream SSE es obligatorio"));
        }

        String ticketHash = tokenHasher.hash(rawTicket);
        return redisTemplate.opsForValue()
                .getAndDelete(buildKey(ticketHash))
                .switchIfEmpty(Mono.error(new InvalidTokenException("El ticket de stream SSE es inválido o ha expirado")))
                .map(this::deserialize);
    }

    private AuthenticatedUser deserialize(String payload) {
        try {
            return objectMapper.readValue(payload, AuthenticatedUser.class);
        } catch (RuntimeException ex) {
            throw new InvalidTokenException("Ticket de stream SSE corrupto o inválido", ex);
        }
    }

    private String buildKey(String ticketHash) {
        return KEY_PREFIX + ticketHash;
    }
}
