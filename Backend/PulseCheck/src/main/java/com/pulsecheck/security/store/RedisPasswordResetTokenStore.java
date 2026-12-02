package com.pulsecheck.security.store;

import com.pulsecheck.config.PasswordResetProperties;
import com.pulsecheck.exception.InvalidTokenException;
import com.pulsecheck.util.TokenGenerator;
import com.pulsecheck.util.TokenHasher;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Reactive Redis implementation of {@link PasswordResetTokenStore}.
 * Stores only the SHA-256 digest of the token and consumes it via atomic {@code GETDEL}.
 */
@Component
@ConditionalOnProperty(name = "pulsecheck.infrastructure.token-store", havingValue = "redis")
@RequiredArgsConstructor
public class RedisPasswordResetTokenStore implements PasswordResetTokenStore {

    private static final String KEY_PREFIX = "auth:pwd-reset:";

    private final ReactiveStringRedisTemplate redisTemplate;
    private final TokenGenerator tokenGenerator;
    private final TokenHasher tokenHasher;
    private final PasswordResetProperties passwordResetProperties;

    @Override
    public Mono<String> createResetToken(String userId) {
        String rawToken = tokenGenerator.generateUrlSafeToken();
        String tokenHash = tokenHasher.hash(rawToken);
        Duration ttl = Duration.ofSeconds(passwordResetProperties.expirationSeconds());

        return redisTemplate.opsForValue()
                .set(buildKey(tokenHash), userId, ttl)
                .thenReturn(rawToken);
    }

    @Override
    public Mono<String> consumeResetToken(String rawResetToken) {
        if (rawResetToken == null || rawResetToken.isBlank()) {
            return Mono.error(new InvalidTokenException("El token de recuperación es obligatorio"));
        }

        String tokenHash = tokenHasher.hash(rawResetToken);
        return redisTemplate.opsForValue()
                .getAndDelete(buildKey(tokenHash))
                .switchIfEmpty(Mono.error(new InvalidTokenException("El enlace de recuperación es inválido o ha expirado")));
    }

    private String buildKey(String tokenHash) {
        return KEY_PREFIX + tokenHash;
    }
}
