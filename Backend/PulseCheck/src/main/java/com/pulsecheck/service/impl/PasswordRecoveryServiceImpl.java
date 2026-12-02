package com.pulsecheck.service.impl;

import com.pulsecheck.config.PasswordResetProperties;
import com.pulsecheck.dto.request.ForgotPasswordRequest;
import com.pulsecheck.dto.request.ResetPasswordRequest;
import com.pulsecheck.dto.response.MessageResponse;
import com.pulsecheck.entity.User;
import com.pulsecheck.exception.InvalidResetTokenException;
import com.pulsecheck.exception.InvalidTokenException;
import com.pulsecheck.repository.UserRepository;
import com.pulsecheck.security.ReactivePasswordHasher;
import com.pulsecheck.security.store.PasswordResetTokenStore;
import com.pulsecheck.security.store.RefreshTokenStore;
import com.pulsecheck.service.PasswordRecoveryService;
import com.pulsecheck.service.notification.PasswordResetNotifier;
import com.pulsecheck.util.EmailNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.Duration;

/**
 * Reactive implementation of {@link PasswordRecoveryService}.
 * Prevents user enumeration on reset requests and revokes all active refresh sessions upon password change.
 */
@Service
@RequiredArgsConstructor
public class PasswordRecoveryServiceImpl implements PasswordRecoveryService {

    public static final String GENERIC_FORGOT_RESPONSE =
            "Si el correo electrónico está registrado, recibirás un enlace para restablecer tu contraseña.";
    public static final String RESET_SUCCESS_RESPONSE =
            "La contraseña se restableció correctamente. Iniciá sesión con tu nueva clave.";

    private final UserRepository userRepository;
    private final PasswordResetTokenStore passwordResetTokenStore;
    private final RefreshTokenStore refreshTokenStore;
    private final ReactivePasswordHasher passwordHasher;
    private final PasswordResetNotifier passwordResetNotifier;
    private final PasswordResetProperties passwordResetProperties;
    private final Clock clock;

    @Override
    public Mono<MessageResponse> requestPasswordReset(ForgotPasswordRequest request) {
        String normalizedEmail = EmailNormalizer.normalize(request.email());
        Duration ttl = Duration.ofSeconds(passwordResetProperties.expirationSeconds());

        return userRepository.findByEmail(normalizedEmail)
                .filter(User::isEnabled)
                .flatMap(user -> passwordResetTokenStore.createResetToken(user.getId())
                        .flatMap(rawToken -> {
                            String resetLink = buildResetLink(rawToken);
                            return passwordResetNotifier.sendPasswordResetLink(
                                    user.getEmail(),
                                    user.getFullName(),
                                    resetLink,
                                    ttl
                            );
                        }))
                .thenReturn(new MessageResponse(GENERIC_FORGOT_RESPONSE));
    }

    @Override
    public Mono<MessageResponse> resetPassword(ResetPasswordRequest request) {
        return passwordResetTokenStore.consumeResetToken(request.token())
                .onErrorMap(InvalidTokenException.class, ex -> new InvalidResetTokenException(ex.getMessage(), ex))
                .flatMap(userRepository::findById)
                .filter(User::isEnabled)
                .switchIfEmpty(Mono.error(new InvalidResetTokenException("El enlace de recuperación es inválido o ha expirado")))
                .flatMap(user -> passwordHasher.hash(request.newPassword())
                        .map(newHash -> user.withUpdatedPassword(newHash, clock.instant()))
                        .flatMap(userRepository::save)
                        .flatMap(savedUser -> refreshTokenStore.revokeAllUserSessions(savedUser.getId())))
                .thenReturn(new MessageResponse(RESET_SUCCESS_RESPONSE));
    }

    private String buildResetLink(String rawToken) {
        return UriComponentsBuilder.fromUriString(passwordResetProperties.frontendResetUrl())
                .queryParam("token", rawToken)
                .build()
                .toUriString();
    }
}
