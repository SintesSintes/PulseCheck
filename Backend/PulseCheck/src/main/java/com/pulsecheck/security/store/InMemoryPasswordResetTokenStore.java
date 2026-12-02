package com.pulsecheck.security.store;

import com.pulsecheck.config.PasswordResetProperties;
import com.pulsecheck.exception.InvalidTokenException;
import com.pulsecheck.util.TokenGenerator;
import com.pulsecheck.util.TokenHasher;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(name = "pulsecheck.infrastructure.token-store", havingValue = "none", matchIfMissing = true)
@RequiredArgsConstructor
public class InMemoryPasswordResetTokenStore implements PasswordResetTokenStore {

    private record ResetEntry(String userId, Instant expiresAt) {
    }

    private final ConcurrentHashMap<String, ResetEntry> resetEntriesByHash = new ConcurrentHashMap<>();

    private final TokenGenerator tokenGenerator;
    private final TokenHasher tokenHasher;
    private final PasswordResetProperties passwordResetProperties;
    private final Clock clock;

    @Override
    public Mono<String> createResetToken(String userId) {
        return Mono.fromCallable(() -> {
            Instant now = clock.instant();
            evictExpired(now);

            String rawToken = tokenGenerator.generateUrlSafeToken();
            String tokenHash = tokenHasher.hash(rawToken);
            Instant expiresAt = now.plusSeconds(passwordResetProperties.expirationSeconds());

            resetEntriesByHash.put(tokenHash, new ResetEntry(userId, expiresAt));
            return rawToken;
        });
    }

    @Override
    public Mono<String> consumeResetToken(String rawResetToken) {
        if (rawResetToken == null || rawResetToken.isBlank()) {
            return Mono.error(new InvalidTokenException("El token de recuperación es obligatorio"));
        }

        return Mono.defer(() -> {
            String tokenHash = tokenHasher.hash(rawResetToken);
            ResetEntry removed = resetEntriesByHash.remove(tokenHash);
            if (removed == null || !removed.expiresAt().isAfter(clock.instant())) {
                return Mono.error(new InvalidTokenException("El enlace de recuperación es inválido o ha expirado"));
            }
            return Mono.just(removed.userId());
        });
    }

    private void evictExpired(Instant now) {
        resetEntriesByHash.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
    }
}
