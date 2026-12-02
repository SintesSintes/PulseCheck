package com.pulsecheck.service.impl;

import com.pulsecheck.dto.request.LoginRequest;
import com.pulsecheck.dto.request.RegisterRequest;
import com.pulsecheck.entity.Role;
import com.pulsecheck.entity.User;
import com.pulsecheck.exception.EmailAlreadyRegisteredException;
import com.pulsecheck.exception.InvalidCredentialsException;
import com.pulsecheck.mapper.UserMapper;
import com.pulsecheck.repository.UserRepository;
import com.pulsecheck.security.AccessTokenClaims;
import com.pulsecheck.security.AuthenticatedUser;
import com.pulsecheck.security.IssuedAccessToken;
import com.pulsecheck.security.ReactivePasswordHasher;
import com.pulsecheck.security.TokenProvider;
import com.pulsecheck.security.store.RefreshSession;
import com.pulsecheck.security.store.RefreshTokenStore;
import com.pulsecheck.security.store.TokenBlacklistStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-02T04:00:00Z");

    @Mock
    private UserRepository userRepository;

    @Mock
    private ReactivePasswordHasher passwordHasher;

    @Mock
    private TokenProvider tokenProvider;

    @Mock
    private RefreshTokenStore refreshTokenStore;

    @Mock
    private TokenBlacklistStore tokenBlacklistStore;

    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(
                userRepository,
                passwordHasher,
                tokenProvider,
                refreshTokenStore,
                tokenBlacklistStore,
                new UserMapper(),
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void shouldRegisterNewUserNormalizeEmailAndIssueTokens() {
        RegisterRequest request = new RegisterRequest("  Pablo@PulseCheck.io ", "SecurePass123", "Pablo Sintes");
        User savedUser = User.builder()
                .id("u-1")
                .email("pablo@pulsecheck.io")
                .passwordHash("$2a$12$hashed")
                .fullName("Pablo Sintes")
                .roles(Set.of(Role.ROLE_USER))
                .enabled(true)
                .createdAt(FIXED_NOW)
                .updatedAt(FIXED_NOW)
                .build();

        when(userRepository.existsByEmail("pablo@pulsecheck.io")).thenReturn(Mono.just(false));
        when(passwordHasher.hash("SecurePass123")).thenReturn(Mono.just("$2a$12$hashed"));
        when(userRepository.save(any(User.class))).thenReturn(Mono.just(savedUser));
        when(tokenProvider.issueAccessToken(any(AuthenticatedUser.class)))
                .thenReturn(new IssuedAccessToken("jwt-token", "jti-1", FIXED_NOW.plusSeconds(900), 900L));
        when(refreshTokenStore.createSession(any(AuthenticatedUser.class)))
                .thenReturn(Mono.just("raw-refresh-token"));

        StepVerifier.create(authService.register(request))
                .assertNext(bundle -> {
                    assertThat(bundle.rawRefreshToken()).isEqualTo("raw-refresh-token");
                    assertThat(bundle.response().accessToken()).isEqualTo("jwt-token");
                    assertThat(bundle.response().tokenType()).isEqualTo("Bearer");
                    assertThat(bundle.response().user().email()).isEqualTo("pablo@pulsecheck.io");
                })
                .verifyComplete();
    }

    @Test
    void shouldRejectDuplicateEmailOnRegister() {
        RegisterRequest request = new RegisterRequest("dup@pulsecheck.io", "SecurePass123", "Pablo");
        when(userRepository.existsByEmail("dup@pulsecheck.io")).thenReturn(Mono.just(true));

        StepVerifier.create(authService.register(request))
                .expectError(EmailAlreadyRegisteredException.class)
                .verify();
    }

    @Test
    void shouldRejectInvalidPasswordOnLogin() {
        User existingUser = User.builder()
                .id("u-1")
                .email("pablo@pulsecheck.io")
                .passwordHash("$2a$12$hashed")
                .fullName("Pablo")
                .roles(Set.of(Role.ROLE_USER))
                .enabled(true)
                .createdAt(FIXED_NOW)
                .updatedAt(FIXED_NOW)
                .build();

        when(userRepository.findByEmail("pablo@pulsecheck.io")).thenReturn(Mono.just(existingUser));
        when(passwordHasher.matches("WrongPass1", "$2a$12$hashed")).thenReturn(Mono.just(false));

        StepVerifier.create(authService.login(new LoginRequest("pablo@pulsecheck.io", "WrongPass1")))
                .expectError(InvalidCredentialsException.class)
                .verify();
    }

    @Test
    void shouldRotateRefreshTokenAndIssueNewPair() {
        RefreshSession session = new RefreshSession(
                "u-1",
                "pablo@pulsecheck.io",
                Set.of(Role.ROLE_USER),
                FIXED_NOW.plusSeconds(3600)
        );
        User user = User.builder()
                .id("u-1")
                .email("pablo@pulsecheck.io")
                .passwordHash("$2a$12$hashed")
                .fullName("Pablo")
                .roles(Set.of(Role.ROLE_USER))
                .enabled(true)
                .createdAt(FIXED_NOW)
                .updatedAt(FIXED_NOW)
                .build();

        when(refreshTokenStore.consumeSession("old-rt")).thenReturn(Mono.just(session));
        when(userRepository.findById("u-1")).thenReturn(Mono.just(user));
        when(tokenProvider.issueAccessToken(any(AuthenticatedUser.class)))
                .thenReturn(new IssuedAccessToken("new-jwt", "jti-2", FIXED_NOW.plusSeconds(900), 900L));
        when(refreshTokenStore.createSession(any(AuthenticatedUser.class)))
                .thenReturn(Mono.just("new-rt"));

        StepVerifier.create(authService.refresh("old-rt"))
                .assertNext(bundle -> {
                    assertThat(bundle.rawRefreshToken()).isEqualTo("new-rt");
                    assertThat(bundle.response().accessToken()).isEqualTo("new-jwt");
                })
                .verifyComplete();
    }

    @Test
    void shouldBlacklistAccessTokenAndRevokeRefreshTokenOnLogout() {
        Instant expiresAt = FIXED_NOW.plusSeconds(600);
        AccessTokenClaims claims = new AccessTokenClaims(
                "jti-logout",
                "u-1",
                "pablo@pulsecheck.io",
                Set.of(Role.ROLE_USER),
                FIXED_NOW,
                expiresAt
        );

        when(tokenProvider.parseAndValidate("raw-at")).thenReturn(claims);
        when(tokenBlacklistStore.blacklist("jti-logout", expiresAt)).thenReturn(Mono.empty());
        when(refreshTokenStore.revokeToken("raw-rt")).thenReturn(Mono.empty());

        StepVerifier.create(authService.logout("raw-at", "raw-rt"))
                .verifyComplete();

        verify(tokenBlacklistStore).blacklist("jti-logout", expiresAt);
        verify(refreshTokenStore).revokeToken("raw-rt");
    }
}
