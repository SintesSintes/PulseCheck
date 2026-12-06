package com.pulsecheck.security.store;

import com.pulsecheck.config.SseProperties;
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
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(name = "pulsecheck.infrastructure.token-store", havingValue = "none", matchIfMissing = true)
@RequiredArgsConstructor
public class InMemorySseTicketStore implements SseTicketStore {

    private record TicketEntry(AuthenticatedUser user, Instant expiresAt) {
    }

    private final ConcurrentHashMap<String, TicketEntry> ticketsByHash = new ConcurrentHashMap<>();

    private final TokenGenerator tokenGenerator;
    private final TokenHasher tokenHasher;
    private final SseProperties sseProperties;
    private final Clock clock;

    @Override
    public Mono<String> createTicket(AuthenticatedUser user) {
        return Mono.fromCallable(() -> {
            Instant now = clock.instant();
            evictExpired(now);

            String rawTicket = tokenGenerator.generateUrlSafeToken();
            String ticketHash = tokenHasher.hash(rawTicket);
            Instant expiresAt = now.plusSeconds(sseProperties.ticketExpirationSeconds());

            ticketsByHash.put(ticketHash, new TicketEntry(user, expiresAt));
            return rawTicket;
        });
    }

    @Override
    public Mono<AuthenticatedUser> consumeTicket(String rawTicket) {
        if (rawTicket == null || rawTicket.isBlank()) {
            return Mono.error(new InvalidTokenException("El ticket de stream SSE es obligatorio"));
        }

        return Mono.defer(() -> {
            String ticketHash = tokenHasher.hash(rawTicket);
            TicketEntry removed = ticketsByHash.remove(ticketHash);
            if (removed == null || !removed.expiresAt().isAfter(clock.instant())) {
                return Mono.error(new InvalidTokenException("El ticket de stream SSE es inválido o ha expirado"));
            }
            return Mono.just(removed.user());
        });
    }

    private void evictExpired(Instant now) {
        ticketsByHash.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
    }
}
