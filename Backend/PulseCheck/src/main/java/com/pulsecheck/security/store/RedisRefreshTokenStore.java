package com.pulsecheck.security.store;

import com.pulsecheck.config.JwtProperties;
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

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Reactive Redis implementation of {@link RefreshTokenStore}.
 * Uses SHA-256 hashed keys, atomic {@code GETDEL} consumption for single-use rotation,
 * and per-user session sets to revoke all active sessions on password reset.
 */
@Component
@ConditionalOnProperty(name = "pulsecheck.infrastructure.token-store", havingValue = "redis")
@RequiredArgsConstructor
public class RedisRefreshTokenStore implements RefreshTokenStore {

    private static final String REFRESH_KEY_PREFIX = "auth:refresh:";
    private static final String USER_SESSIONS_KEY_PREFIX = "auth:user-refresh:";

    private final ReactiveStringRedisTemplate redisTemplate;
    private final TokenGenerator tokenGenerator;
    private final TokenHasher tokenHasher;
    private final JwtProperties jwtProperties;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Override
    public Mono<String> createSession(AuthenticatedUser user) {
        String rawToken = tokenGenerator.generateUrlSafeToken();
        String tokenHash = tokenHasher.hash(rawToken);
        Duration ttl = Duration.ofSeconds(jwtProperties.refreshExpirationSeconds());
        Instant expiresAt = clock.instant().plus(ttl);

        RefreshSession session = new RefreshSession(
                user.userId(),
                user.email(),
                user.roles(),
                expiresAt
        );

        String serializedSession = serialize(session);
        String refreshKey = buildRefreshKey(tokenHash);
        String userSessionsKey = buildUserSessionsKey(user.userId());

        return redisTemplate.opsForValue()
                .set(refreshKey, serializedSession, ttl)
                .then(redisTemplate.opsForSet().add(userSessionsKey, tokenHash))
                .then(redisTemplate.expire(userSessionsKey, ttl))
                .thenReturn(rawToken);
    }

    @Override
    public Mono<RefreshSession> consumeSession(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return Mono.error(new InvalidTokenException("No se encontró el refresh token"));
        }

        String tokenHash = tokenHasher.hash(rawRefreshToken);
        String refreshKey = buildRefreshKey(tokenHash);

        return redisTemplate.opsForValue()
                .getAndDelete(refreshKey)
                .switchIfEmpty(Mono.error(new InvalidTokenException("Refresh token inválido, expirado o revocado")))
                .flatMap(payload -> {
                    RefreshSession session = deserialize(payload);
                    return redisTemplate.opsForSet()
                            .remove(buildUserSessionsKey(session.userId()), tokenHash)
                            .then(validateNotExpired(session));
                });
    }

    @Override
    public Mono<Void> revokeToken(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return Mono.empty();
        }

        String tokenHash = tokenHasher.hash(rawRefreshToken);
        String refreshKey = buildRefreshKey(tokenHash);

        return redisTemplate.opsForValue()
                .getAndDelete(refreshKey)
                .flatMap(payload -> {
                    RefreshSession session = deserialize(payload);
                    return redisTemplate.opsForSet()
                            .remove(buildUserSessionsKey(session.userId()), tokenHash)
                            .then();
                })
                .onErrorComplete();
    }

    @Override
    public Mono<Void> revokeAllUserSessions(String userId) {
        String userSessionsKey = buildUserSessionsKey(userId);
        return redisTemplate.opsForSet()
                .members(userSessionsKey)
                .map(this::buildRefreshKey)
                .flatMap(redisTemplate::delete)
                .then(redisTemplate.delete(userSessionsKey))
                .then();
    }

    private Mono<RefreshSession> validateNotExpired(RefreshSession session) {
        if (!session.expiresAt().isAfter(clock.instant())) {
            return Mono.error(new InvalidTokenException("La sesión de refresh ha expirado"));
        }
        return Mono.just(session);
    }

    private String serialize(RefreshSession session) {
        return objectMapper.writeValueAsString(session);
    }

    private RefreshSession deserialize(String payload) {
        try {
            return objectMapper.readValue(payload, RefreshSession.class);
        } catch (RuntimeException ex) {
            throw new InvalidTokenException("Sesión de refresh corrupta o inválida", ex);
        }
    }

    private String buildRefreshKey(String tokenHash) {
        return REFRESH_KEY_PREFIX + tokenHash;
    }

    private String buildUserSessionsKey(String userId) {
        return USER_SESSIONS_KEY_PREFIX + userId;
    }
}
