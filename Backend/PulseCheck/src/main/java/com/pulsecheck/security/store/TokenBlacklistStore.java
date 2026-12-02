package com.pulsecheck.security.store;

import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * Port for revoking and checking revoked JWT identifiers ({@code jti}).
 */
public interface TokenBlacklistStore {

    Mono<Void> blacklist(String jti, Instant expiresAt);

    Mono<Boolean> isBlacklisted(String jti);
}
