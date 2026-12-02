package com.pulsecheck.service.notification;

import com.pulsecheck.config.PasswordResetProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;

/**
 * Production SMTP {@link PasswordResetNotifier} adapter isolated on
 * {@code boundedElastic},
 * active when {@code pulsecheck.infrastructure.email-provider=Smtp}.
 */
@Component
@ConditionalOnProperty(name = "pulsecheck.infrastructure.email-provider", havingValue = "smtp")
@RequiredArgsConstructor
public class SmtpPasswordResetNotifier implements PasswordResetNotifier {

    private final JavaMailSender mailSender;
    private final PasswordResetProperties passwordResetProperties;

    @Override
    public Mono<Void> sendPasswordResetLink(String email, String fullName, String resetLink, Duration expiration) {
        return Mono.fromRunnable(() -> {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(passwordResetProperties.mailFrom());
            message.setTo(email);
            message.setSubject("PulseCheck - Recuperación de contraseña");
            message.setText(buildEmailBody(fullName, resetLink, expiration));
            mailSender.send(message);
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    private String buildEmailBody(String fullName, String resetLink, Duration expiration) {
        return """
                Hola %s,

                Recibimos una solicitud para restablecer tu contraseña en PulseCheck.
                Usá el siguiente enlace de un solo uso (válido por %d minutos):

                %s

                Si no solicitaste este cambio, podés ignorar este correo de forma segura.
                """.formatted(fullName, expiration.toMinutes(), resetLink);
    }
}
