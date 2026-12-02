package com.pulsecheck.security.store;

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
public class InMemoryTokenBlacklistStore implements TokenBlacklistStore {

    private final ConcurrentHashMap<String, Instant> blacklistedJtis = new ConcurrentHashMap<>();
    private final Clock clock;

    @Override
    public Mono<Void> blacklist(String jti, Instant expiresAt) {
        return Mono.fromRunnable(() -> {
            Instant now = clock.instant();
            evictExpired(now);
            if (expiresAt.isAfter(now)) {
                blacklistedJtis.put(jti, expiresAt);
            }
        });
    }

    @Override
    public Mono<Boolean> isBlacklisted(String jti) {
        return Mono.fromCallable(() -> {
            Instant now = clock.instant();
            Instant expiresAt = blacklistedJtis.get(jti);
            if (expiresAt == null) {
                return false;
            }
            if (!expiresAt.isAfter(now)) {
                blacklistedJtis.remove(jti, expiresAt);
                return false;
            }
            return true;
        });
    }

    private void evictExpired(Instant now) {
        blacklistedJtis.entrySet().removeIf(entry -> !entry.getValue().isAfter(now));
    }
}
