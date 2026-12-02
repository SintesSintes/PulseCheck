package com.pulsecheck.security.store;

import com.pulsecheck.config.JwtProperties;
import com.pulsecheck.exception.InvalidTokenException;
import com.pulsecheck.security.AuthenticatedUser;
import com.pulsecheck.util.TokenGenerator;
import com.pulsecheck.util.TokenHasher;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(name = "pulsecheck.infrastructure.token-store", havingValue = "none", matchIfMissing = true)
@RequiredArgsConstructor
public class InMemoryRefreshTokenStore implements RefreshTokenStore {

    private final ConcurrentHashMap<String, RefreshSession> sessionsByHash = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Set<String>> hashesByUserId = new ConcurrentHashMap<>();

    private final TokenGenerator tokenGenerator;
    private final TokenHasher tokenHasher;
    private final JwtProperties jwtProperties;
    private final Clock clock;

    @Override
    public Mono<String> createSession(AuthenticatedUser user) {
        return Mono.fromCallable(() -> {
            Instant now = clock.instant();
            evictExpired(now);

            String rawToken = tokenGenerator.generateUrlSafeToken();
            String tokenHash = tokenHasher.hash(rawToken);
            Instant expiresAt = now.plusSeconds(jwtProperties.refreshExpirationSeconds());

            RefreshSession session = new RefreshSession(
                    user.userId(),
                    user.email(),
                    user.roles(),
                    expiresAt);

            sessionsByHash.put(tokenHash, session);
            hashesByUserId
                    .computeIfAbsent(user.userId(), ignored -> ConcurrentHashMap.newKeySet())
                    .add(tokenHash);

            return rawToken;
        });
    }

    @Override
    public Mono<RefreshSession> consumeSession(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return Mono.error(new InvalidTokenException("No se encontró el refresh token"));
        }

        return Mono.defer(() -> {
            String tokenHash = tokenHasher.hash(rawRefreshToken);
            RefreshSession removed = sessionsByHash.remove(tokenHash);
            if (removed == null) {
                return Mono.error(new InvalidTokenException("Refresh token inválido, expirado o revocado"));
            }

            removeHashFromUserIndex(removed.userId(), tokenHash);

            if (!removed.expiresAt().isAfter(clock.instant())) {
                return Mono.error(new InvalidTokenException("La sesión de refresh ha expirado"));
            }
            return Mono.just(removed);
        });
    }

    @Override
    public Mono<Void> revokeToken(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return Mono.empty();
        }

        return Mono.fromRunnable(() -> {
            String tokenHash = tokenHasher.hash(rawRefreshToken);
            RefreshSession removed = sessionsByHash.remove(tokenHash);
            if (removed != null) {
                removeHashFromUserIndex(removed.userId(), tokenHash);
            }
        });
    }

    @Override
    public Mono<Void> revokeAllUserSessions(String userId) {
        return Mono.fromRunnable(() -> {
            Set<String> hashes = hashesByUserId.remove(userId);
            if (hashes != null) {
                hashes.forEach(sessionsByHash::remove);
            }
        });
    }

    private void removeHashFromUserIndex(String userId, String tokenHash) {
        Set<String> userHashes = hashesByUserId.get(userId);
        if (userHashes != null) {
            userHashes.remove(tokenHash);
        }
    }

    private void evictExpired(Instant now) {
        sessionsByHash.forEach((hash, session) -> {
            if (!session.expiresAt().isAfter(now) && sessionsByHash.remove(hash, session)) {
                removeHashFromUserIndex(session.userId(), hash);
            }
        });
    }
}
