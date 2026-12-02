package com.pulsecheck.security.store;

import com.pulsecheck.config.JwtProperties;
import com.pulsecheck.config.PasswordResetProperties;
import com.pulsecheck.entity.Role;
import com.pulsecheck.exception.InvalidTokenException;
import com.pulsecheck.security.AuthenticatedUser;
import com.pulsecheck.util.SecureRandomTokenGenerator;
import com.pulsecheck.util.Sha256TokenHasher;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryTokenStoresTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-02T04:00:00Z");

    @Test
    void blacklistStoreShouldRespectExpirationDeterministically() {
        InMemoryTokenBlacklistStore activeStore = new InMemoryTokenBlacklistStore(Clock.fixed(FIXED_NOW, ZoneOffset.UTC));

        StepVerifier.create(activeStore.blacklist("jti-1", FIXED_NOW.plusSeconds(60))
                        .then(activeStore.isBlacklisted("jti-1")))
                .expectNext(true)
                .verifyComplete();

        StepVerifier.create(activeStore.blacklist("jti-expired", FIXED_NOW)
                        .then(activeStore.isBlacklisted("jti-expired")))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    void refreshStoreShouldEnforceSingleUseConsumptionAndGlobalUserRevocation() {
        InMemoryRefreshTokenStore store = new InMemoryRefreshTokenStore(
                new SecureRandomTokenGenerator(),
                new Sha256TokenHasher(),
                new JwtProperties("test_secret_key_with_at_least_32_characters_for_hs256!", "pulsecheck-api", 900L, 604800L),
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
        AuthenticatedUser user = new AuthenticatedUser("u-1", "pablo@pulsecheck.io", Set.of(Role.ROLE_USER));

        String rawToken = store.createSession(user).block();
        assertThat(rawToken).isNotBlank();

        StepVerifier.create(store.consumeSession(rawToken))
                .assertNext(session -> assertThat(session.userId()).isEqualTo("u-1"))
                .verifyComplete();

        // Second attempt with the same token must fail (atomic single-use rotation)
        StepVerifier.create(store.consumeSession(rawToken))
                .expectError(InvalidTokenException.class)
                .verify();

        // Revoking all sessions for user invalidates active tokens
        String secondToken = store.createSession(user).block();
        StepVerifier.create(store.revokeAllUserSessions("u-1")
                        .then(store.consumeSession(secondToken)))
                .expectError(InvalidTokenException.class)
                .verify();
    }

    @Test
    void passwordResetStoreShouldConsumeTokenOnlyOnce() {
        InMemoryPasswordResetTokenStore store = new InMemoryPasswordResetTokenStore(
                new SecureRandomTokenGenerator(),
                new Sha256TokenHasher(),
                new PasswordResetProperties(900L, "http://localhost:4200/reset-password", "no-reply@pulsecheck.local"),
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );

        String resetToken = store.createResetToken("u-99").block();

        StepVerifier.create(store.consumeResetToken(resetToken))
                .expectNext("u-99")
                .verifyComplete();

        StepVerifier.create(store.consumeResetToken(resetToken))
                .expectError(InvalidTokenException.class)
                .verify();
    }
}
