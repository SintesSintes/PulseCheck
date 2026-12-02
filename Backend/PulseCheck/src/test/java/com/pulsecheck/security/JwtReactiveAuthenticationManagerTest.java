package com.pulsecheck.security;

import com.pulsecheck.entity.Role;
import com.pulsecheck.security.store.TokenBlacklistStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtReactiveAuthenticationManagerTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-02T04:00:00Z");

    @Mock
    private TokenProvider tokenProvider;

    @Mock
    private TokenBlacklistStore tokenBlacklistStore;

    private JwtReactiveAuthenticationManager authenticationManager;

    @BeforeEach
    void setUp() {
        authenticationManager = new JwtReactiveAuthenticationManager(tokenProvider, tokenBlacklistStore);
    }

    @Test
    void shouldAuthenticateValidNonBlacklistedToken() {
        AccessTokenClaims claims = new AccessTokenClaims(
                "jti-1",
                "user-1",
                "user@pulsecheck.io",
                Set.of(Role.ROLE_USER),
                FIXED_NOW,
                FIXED_NOW.plusSeconds(900)
        );
        when(tokenProvider.parseAndValidate("valid.jwt")).thenReturn(claims);
        when(tokenBlacklistStore.isBlacklisted("jti-1")).thenReturn(Mono.just(false));

        Authentication unauthenticated = UsernamePasswordAuthenticationToken.unauthenticated("valid.jwt", "valid.jwt");

        StepVerifier.create(authenticationManager.authenticate(unauthenticated))
                .assertNext(auth -> {
                    assertThat(auth.isAuthenticated()).isTrue();
                    assertThat(auth.getPrincipal()).isInstanceOf(AuthenticatedUser.class);
                    AuthenticatedUser principal = (AuthenticatedUser) auth.getPrincipal();
                    assertThat(principal.userId()).isEqualTo("user-1");
                    assertThat(auth.getAuthorities())
                            .extracting("authority")
                            .containsExactly("ROLE_USER");
                })
                .verifyComplete();
    }

    @Test
    void shouldRejectBlacklistedToken() {
        AccessTokenClaims claims = new AccessTokenClaims(
                "jti-revoked",
                "user-1",
                "user@pulsecheck.io",
                Set.of(Role.ROLE_USER),
                FIXED_NOW,
                FIXED_NOW.plusSeconds(900)
        );
        when(tokenProvider.parseAndValidate("revoked.jwt")).thenReturn(claims);
        when(tokenBlacklistStore.isBlacklisted("jti-revoked")).thenReturn(Mono.just(true));

        Authentication unauthenticated = UsernamePasswordAuthenticationToken.unauthenticated("revoked.jwt", "revoked.jwt");

        StepVerifier.create(authenticationManager.authenticate(unauthenticated))
                .expectError(BadCredentialsException.class)
                .verify();
    }
}
