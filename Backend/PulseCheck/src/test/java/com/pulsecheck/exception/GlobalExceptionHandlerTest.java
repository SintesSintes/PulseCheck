package com.pulsecheck.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-06T03:00:00Z");

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler(Clock.fixed(FIXED_NOW, ZoneOffset.UTC));
    }

    @Test
    void shouldReturn404WithPathAndDeterministicTimestamp() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/monitors/abc").build();

        ProblemDetail problem = handler.handleResourceNotFound(
                new ResourceNotFoundException("No se encontró el monitor con id: abc"),
                request
        );

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(problem.getInstance()).isEqualTo(URI.create("/api/monitors/abc"));
        assertThat(problem.getProperties()).containsEntry("timestamp", FIXED_NOW);
    }

    @Test
    void shouldReturn429WhenTooManyStreamSubscribers() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/monitors/stream").build();

        ProblemDetail problem = handler.handleTooManySubscribers(
                new TooManyStreamSubscribersException("Límite alcanzado"),
                request
        );

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
        assertThat(problem.getInstance()).isEqualTo(URI.create("/api/monitors/stream"));
    }

    @Test
    void shouldReturn403OnAccessDenied() {
        MockServerHttpRequest request = MockServerHttpRequest.delete("/api/monitors/1").build();

        ProblemDetail problem = handler.handleAccessDenied(new AccessDeniedException("Denied"), request);

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(problem.getInstance()).isEqualTo(URI.create("/api/monitors/1"));
    }

    @Test
    void shouldMapResponseStatusExceptionCleanly() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/unknown").build();

        ProblemDetail problem = handler.handleResponseStatus(
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Ruta inexistente"),
                request
        );

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(problem.getDetail()).isEqualTo("Ruta inexistente");
    }

    @Test
    void shouldNeverExposeInternalExceptionMessageOrStackTraceOn500() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/monitors").build();
        RuntimeException internalException = new NullPointerException("Secret internal DB connection string leaked");

        ProblemDetail problem = handler.handleUnexpectedException(internalException, request);

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
        assertThat(problem.getDetail()).isEqualTo("Ocurrió un error interno inesperado");
        assertThat(problem.getDetail()).doesNotContain("Secret internal DB");
        assertThat(problem.getDetail()).doesNotContain("NullPointerException");
        assertThat(problem.getInstance()).isEqualTo(URI.create("/api/monitors"));
        assertThat(problem.getProperties()).containsEntry("timestamp", FIXED_NOW);
    }
}
