package com.pulsecheck.service.impl;

import com.pulsecheck.config.PasswordResetProperties;
import com.pulsecheck.dto.request.ForgotPasswordRequest;
import com.pulsecheck.dto.request.ResetPasswordRequest;
import com.pulsecheck.entity.Role;
import com.pulsecheck.entity.User;
import com.pulsecheck.exception.InvalidResetTokenException;
import com.pulsecheck.exception.InvalidTokenException;
import com.pulsecheck.repository.UserRepository;
import com.pulsecheck.security.ReactivePasswordHasher;
import com.pulsecheck.security.store.PasswordResetTokenStore;
import com.pulsecheck.security.store.RefreshTokenStore;
import com.pulsecheck.service.notification.PasswordResetNotifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordRecoveryServiceImplTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-02T04:00:00Z");

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetTokenStore passwordResetTokenStore;

    @Mock
    private RefreshTokenStore refreshTokenStore;

    @Mock
    private ReactivePasswordHasher passwordHasher;

    @Mock
    private PasswordResetNotifier passwordResetNotifier;

    private PasswordRecoveryServiceImpl recoveryService;

    @BeforeEach
    void setUp() {
        PasswordResetProperties props = new PasswordResetProperties(
                900L,
                "http://localhost:4200/reset-password",
                "no-reply@pulsecheck.local"
        );
        recoveryService = new PasswordRecoveryServiceImpl(
                userRepository,
                passwordResetTokenStore,
                refreshTokenStore,
                passwordHasher,
                passwordResetNotifier,
                props,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void shouldReturnConstantMessageWithoutNotifyingWhenEmailDoesNotExist() {
        when(userRepository.findByEmail("unknown@pulsecheck.io")).thenReturn(Mono.empty());

        StepVerifier.create(recoveryService.requestPasswordReset(new ForgotPasswordRequest("unknown@pulsecheck.io")))
                .assertNext(response -> assertThat(response.message())
                        .isEqualTo(PasswordRecoveryServiceImpl.GENERIC_FORGOT_RESPONSE))
                .verifyComplete();

        verifyNoInteractions(passwordResetTokenStore, passwordResetNotifier);
    }

    @Test
    void shouldCreateOneTimeTokenAndNotifyWhenUserExists() {
        User user = User.builder()
                .id("u-1")
                .email("pablo@pulsecheck.io")
                .passwordHash("old-hash")
                .fullName("Pablo")
                .roles(Set.of(Role.ROLE_USER))
                .enabled(true)
                .createdAt(FIXED_NOW.minusSeconds(3600))
                .updatedAt(FIXED_NOW.minusSeconds(3600))
                .build();

        when(userRepository.findByEmail("pablo@pulsecheck.io")).thenReturn(Mono.just(user));
        when(passwordResetTokenStore.createResetToken("u-1")).thenReturn(Mono.just("tok_abc123"));
        when(passwordResetNotifier.sendPasswordResetLink(
                "pablo@pulsecheck.io",
                "Pablo",
                "http://localhost:4200/reset-password?token=tok_abc123",
                Duration.ofSeconds(900)
        )).thenReturn(Mono.empty());

        StepVerifier.create(recoveryService.requestPasswordReset(new ForgotPasswordRequest("Pablo@PulseCheck.io")))
                .assertNext(response -> assertThat(response.message())
                        .isEqualTo(PasswordRecoveryServiceImpl.GENERIC_FORGOT_RESPONSE))
                .verifyComplete();

        verify(passwordResetNotifier).sendPasswordResetLink(
                "pablo@pulsecheck.io",
                "Pablo",
                "http://localhost:4200/reset-password?token=tok_abc123",
                Duration.ofSeconds(900)
        );
    }

    @Test
    void shouldResetPasswordAndRevokeAllUserSessions() {
        User user = User.builder()
                .id("u-1")
                .email("pablo@pulsecheck.io")
                .passwordHash("old-hash")
                .fullName("Pablo")
                .roles(Set.of(Role.ROLE_USER))
                .enabled(true)
                .createdAt(FIXED_NOW.minusSeconds(3600))
                .updatedAt(FIXED_NOW.minusSeconds(3600))
                .build();

        when(passwordResetTokenStore.consumeResetToken("tok_abc123")).thenReturn(Mono.just("u-1"));
        when(userRepository.findById("u-1")).thenReturn(Mono.just(user));
        when(passwordHasher.hash("NewStrongPass9")).thenReturn(Mono.just("new-hash"));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        when(refreshTokenStore.revokeAllUserSessions("u-1")).thenReturn(Mono.empty());

        StepVerifier.create(recoveryService.resetPassword(new ResetPasswordRequest("tok_abc123", "NewStrongPass9")))
                .assertNext(response -> assertThat(response.message())
                        .isEqualTo(PasswordRecoveryServiceImpl.RESET_SUCCESS_RESPONSE))
                .verifyComplete();

        verify(refreshTokenStore).revokeAllUserSessions("u-1");
    }

    @Test
    void shouldMapExpiredResetTokenToInvalidResetTokenException() {
        when(passwordResetTokenStore.consumeResetToken("expired-tok"))
                .thenReturn(Mono.error(new InvalidTokenException("Expirado")));

        StepVerifier.create(recoveryService.resetPassword(new ResetPasswordRequest("expired-tok", "NewStrongPass9")))
                .expectError(InvalidResetTokenException.class)
                .verify();
    }
}
