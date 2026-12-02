package com.pulsecheck.security.store;

import com.pulsecheck.security.AuthenticatedUser;
import reactor.core.publisher.Mono;

/**
 * Port for issuing, atomically rotating, and revoking opaque refresh tokens.
 */
public interface RefreshTokenStore {

    Mono<String> createSession(AuthenticatedUser user);

    Mono<RefreshSession> consumeSession(String rawRefreshToken);

    Mono<Void> revokeToken(String rawRefreshToken);

    Mono<Void> revokeAllUserSessions(String userId);
}
