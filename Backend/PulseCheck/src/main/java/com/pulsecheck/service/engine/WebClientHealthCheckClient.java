package com.pulsecheck.service.engine;

import com.pulsecheck.config.EngineProperties;
import com.pulsecheck.entity.Monitor;
import com.pulsecheck.exception.InvalidUrlException;
import com.pulsecheck.service.HealthCheckClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.Exceptions;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
@RequiredArgsConstructor
public class WebClientHealthCheckClient implements HealthCheckClient {

    private static final int MAX_ERROR_MESSAGE_LENGTH = 255;

    private final WebClient healthCheckWebClient;
    private final SsrfProtectionGuard ssrfProtectionGuard;
    private final EngineProperties engineProperties;
    private final Clock clock;

    @Override
    public Mono<HealthCheckOutcome> executeCheck(Monitor monitor) {
        long timeoutMs = monitor.getTimeoutMs() != null
                ? monitor.getTimeoutMs()
                : engineProperties.defaultTimeoutMs();

        return Mono.defer(() -> {
            long startNanos = System.nanoTime();

            return ssrfProtectionGuard.verifyAllowed(monitor.getUrl())
                    .then(healthCheckWebClient.get()
                            .uri(monitor.getUrl())
                            .exchangeToMono(response -> response.releaseBody()
                                    .thenReturn(response.statusCode().value()))
                            .timeout(Duration.ofMillis(timeoutMs)))
                    .map(statusCode -> buildStatusOutcome(
                            statusCode,
                            monitor.getExpectedStatusCode(),
                            elapsedMillis(startNanos),
                            clock.instant()))
                    .onErrorResume(throwable -> Mono.just(mapFailureOutcome(
                            throwable,
                            elapsedMillis(startNanos),
                            clock.instant())));
        });
    }

    private HealthCheckOutcome buildStatusOutcome(
            int statusCode,
            Integer expectedStatusCode,
            long latencyMs,
            Instant checkedAt) {
        if (expectedStatusCode != null && statusCode == expectedStatusCode) {
            return HealthCheckOutcome.up(statusCode, latencyMs, checkedAt);
        }
        String message = "Código HTTP inesperado: " + statusCode
                + " (esperado " + expectedStatusCode + ")";
        return HealthCheckOutcome.down(statusCode, latencyMs, message, checkedAt);
    }

    private HealthCheckOutcome mapFailureOutcome(Throwable throwable, long latencyMs, Instant checkedAt) {
        Throwable cause = Exceptions.unwrap(throwable);
        return switch (cause) {
            case TimeoutException ignored ->
                    HealthCheckOutcome.timeout(latencyMs, "Tiempo de espera agotado", checkedAt);
            case io.netty.handler.timeout.TimeoutException ignored ->
                    HealthCheckOutcome.timeout(latencyMs, "Tiempo de espera agotado en la conexión", checkedAt);
            case InvalidUrlException ex ->
                    HealthCheckOutcome.down(null, latencyMs, sanitizeMessage(ex.getMessage()), checkedAt);
            case WebClientRequestException ex ->
                    HealthCheckOutcome.down(null, latencyMs, buildNetworkErrorMessage(ex), checkedAt);
            default ->
                    HealthCheckOutcome.down(null, latencyMs, "Error de comunicación al verificar el servicio", checkedAt);
        };
    }

    private String buildNetworkErrorMessage(WebClientRequestException ex) {
        Throwable root = ex.getMostSpecificCause();
        String detail = root != null && root.getMessage() != null && !root.getMessage().isBlank()
                ? root.getMessage()
                : "Error de red o DNS al conectar con el servicio";
        return sanitizeMessage(detail);
    }

    private String sanitizeMessage(String rawMessage) {
        if (rawMessage == null || rawMessage.isBlank()) {
            return "Error desconocido";
        }
        String singleLine = rawMessage.replace('\r', ' ').replace('\n', ' ').trim();
        if (singleLine.length() <= MAX_ERROR_MESSAGE_LENGTH) {
            return singleLine;
        }
        return singleLine.substring(0, MAX_ERROR_MESSAGE_LENGTH);
    }

    private long elapsedMillis(long startNanos) {
        return Math.max(0L, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos));
    }
}
