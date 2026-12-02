package com.pulsecheck.service.notification;

import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Outbound port for delivering one-time password recovery links.
 */
public interface PasswordResetNotifier {

    Mono<Void> sendPasswordResetLink(String email, String fullName, String resetLink, Duration expiration);
}
