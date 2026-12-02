package com.pulsecheck.security;

import com.pulsecheck.config.JwtProperties;
import com.pulsecheck.entity.Role;
import com.pulsecheck.exception.InvalidTokenException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    private static final String SECRET = "test_secret_key_with_at_least_32_characters_for_hs256!";
    private static final String ISSUER = "pulsecheck-api";
    private static final Instant FIXED_NOW = Instant.parse("2026-12-02T04:00:00Z");

    @Test
    void shouldIssueAndValidateAccessTokenDeterministically() {
        Clock fixedClock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        JwtProperties props = new JwtProperties(SECRET, ISSUER, 900L, 604800L);
        JwtTokenProvider provider = new JwtTokenProvider(props, fixedClock);

        AuthenticatedUser user = new AuthenticatedUser("user-123", "dev@pulsecheck.io", Set.of(Role.ROLE_USER));

        IssuedAccessToken issued = provider.issueAccessToken(user);
        AccessTokenClaims claims = provider.parseAndValidate(issued.token());

        assertThat(issued.expiresInSeconds()).isEqualTo(900L);
        assertThat(issued.expiresAt()).isEqualTo(FIXED_NOW.plusSeconds(900L));
        assertThat(claims.jti()).isEqualTo(issued.jti());
        assertThat(claims.userId()).isEqualTo("user-123");
        assertThat(claims.email()).isEqualTo("dev@pulsecheck.io");
        assertThat(claims.roles()).containsExactly(Role.ROLE_USER);
        assertThat(claims.issuedAt()).isEqualTo(FIXED_NOW);
        assertThat(claims.expiresAt()).isEqualTo(FIXED_NOW.plusSeconds(900L));
    }

    @Test
    void shouldRejectExpiredAccessTokenWhenClockAdvancesPastExpiration() {
        JwtProperties props = new JwtProperties(SECRET, ISSUER, 900L, 604800L);
        JwtTokenProvider issueProvider = new JwtTokenProvider(props, Clock.fixed(FIXED_NOW, ZoneOffset.UTC));
        JwtTokenProvider expiredParser = new JwtTokenProvider(
                props,
                Clock.fixed(FIXED_NOW.plusSeconds(901L), ZoneOffset.UTC)
        );

        AuthenticatedUser user = new AuthenticatedUser("user-123", "dev@pulsecheck.io", Set.of(Role.ROLE_USER));
        IssuedAccessToken issued = issueProvider.issueAccessToken(user);

        assertThatThrownBy(() -> expiredParser.parseAndValidate(issued.token()))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void shouldRejectTamperedTokenSignature() {
        JwtProperties props = new JwtProperties(SECRET, ISSUER, 900L, 604800L);
        JwtTokenProvider provider = new JwtTokenProvider(props, Clock.fixed(FIXED_NOW, ZoneOffset.UTC));
        JwtTokenProvider otherSecretProvider = new JwtTokenProvider(
                new JwtProperties("another_secret_key_with_at_least_32_characters_hs256!", ISSUER, 900L, 604800L),
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );

        AuthenticatedUser user = new AuthenticatedUser("user-123", "dev@pulsecheck.io", Set.of(Role.ROLE_USER));
        IssuedAccessToken issued = provider.issueAccessToken(user);

        assertThatThrownBy(() -> otherSecretProvider.parseAndValidate(issued.token()))
                .isInstanceOf(InvalidTokenException.class);
    }
}
