package com.pulsecheck.security.store;

import reactor.core.publisher.Mono;

/**
 * Port for issuing and atomically consuming one-time password reset tokens.
 */
public interface PasswordResetTokenStore {

    Mono<String> createResetToken(String userId);

    Mono<String> consumeResetToken(String rawResetToken);
}
