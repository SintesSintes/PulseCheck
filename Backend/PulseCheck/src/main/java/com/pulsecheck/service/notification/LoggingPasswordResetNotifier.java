package com.pulsecheck.service.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Console-logging {@link PasswordResetNotifier} adapter active when
 * {@code pulsecheck.infrastructure.email-provider=None}.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "pulsecheck.infrastructure.email-provider", havingValue = "none", matchIfMissing = true)
public class LoggingPasswordResetNotifier implements PasswordResetNotifier {

    @Override
    public Mono<Void> sendPasswordResetLink(String email, String fullName, String resetLink, Duration expiration) {
        return Mono.fromRunnable(() -> log.info(
                "[LOCAL PASSWORD RESET] Destinatario={} ({}) | Vigencia={} min | Link={}",
                email,
                fullName,
                expiration.toMinutes(),
                resetLink));
    }
}
