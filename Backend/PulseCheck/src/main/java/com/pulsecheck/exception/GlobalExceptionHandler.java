package com.pulsecheck.exception;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;

import java.net.URI;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private static final String TIMESTAMP_PROPERTY = "timestamp";
    private static final String ERRORS_PROPERTY = "errors";

    private final Clock clock;

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    public ProblemDetail handleEmailAlreadyRegistered(
            EmailAlreadyRegisteredException ex,
            ServerHttpRequest request) {
        return buildProblem(HttpStatus.CONFLICT, "Correo ya registrado", ex.getMessage(), "email-already-registered", request);
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ProblemDetail handleDuplicateResource(
            DuplicateResourceException ex,
            ServerHttpRequest request) {
        return buildProblem(HttpStatus.CONFLICT, "Recurso duplicado", ex.getMessage(), "duplicate-resource", request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleResourceNotFound(
            ResourceNotFoundException ex,
            ServerHttpRequest request) {
        return buildProblem(HttpStatus.NOT_FOUND, "Recurso no encontrado", ex.getMessage(), "resource-not-found", request);
    }

    @ExceptionHandler(InvalidUrlException.class)
    public ProblemDetail handleInvalidUrl(
            InvalidUrlException ex,
            ServerHttpRequest request) {
        log.warn("[SECURITY] URL rechazada en {} (motivo={})", request.getPath().value(), ex.getMessage());
        return buildProblem(HttpStatus.BAD_REQUEST, "URL inválida", ex.getMessage(), "invalid-url", request);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentials(
            InvalidCredentialsException ex,
            ServerHttpRequest request) {
        log.warn("[SECURITY] Credenciales inválidas en {}", request.getPath().value());
        return buildProblem(HttpStatus.UNAUTHORIZED, "No autorizado", ex.getMessage(), "invalid-credentials", request);
    }

    @ExceptionHandler(InvalidTokenException.class)
    public ProblemDetail handleInvalidToken(
            InvalidTokenException ex,
            ServerHttpRequest request) {
        log.warn("[SECURITY] Token inválido o expirado en {}", request.getPath().value());
        return buildProblem(HttpStatus.UNAUTHORIZED, "Token inválido", ex.getMessage(), "invalid-token", request);
    }

    @ExceptionHandler(InvalidResetTokenException.class)
    public ProblemDetail handleInvalidResetToken(
            InvalidResetTokenException ex,
            ServerHttpRequest request) {
        log.warn("[SECURITY] Token de recuperación inválido en {}", request.getPath().value());
        return buildProblem(HttpStatus.BAD_REQUEST, "Token de recuperación inválido", ex.getMessage(), "invalid-reset-token", request);
    }

    @ExceptionHandler(TooManyStreamSubscribersException.class)
    public ProblemDetail handleTooManySubscribers(
            TooManyStreamSubscribersException ex,
            ServerHttpRequest request) {
        log.warn("[SECURITY] Límite de suscriptores SSE alcanzado en {}", request.getPath().value());
        return buildProblem(
                HttpStatus.TOO_MANY_REQUESTS,
                "Límite de conexiones alcanzado",
                ex.getMessage(),
                "too-many-stream-subscribers",
                request
        );
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(
            AccessDeniedException ex,
            ServerHttpRequest request) {
        log.warn("[SECURITY] Acceso denegado en {}", request.getPath().value());
        return buildProblem(
                HttpStatus.FORBIDDEN,
                "Acceso denegado",
                "No tenés permisos suficientes para acceder a este recurso",
                "access-denied",
                request
        );
    }

    @ExceptionHandler(WebExchangeBindException.class)
    public ProblemDetail handleValidationErrors(
            WebExchangeBindException ex,
            ServerHttpRequest request) {
        ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                "Error de validación",
                "Uno o más campos de la solicitud no cumplen las reglas de validación",
                "validation-error",
                request
        );
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getFieldErrors()) {
            fieldErrors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        problem.setProperty(ERRORS_PROPERTY, fieldErrors);
        return problem;
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail handleMethodValidationErrors(
            HandlerMethodValidationException ex,
            ServerHttpRequest request) {
        ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                "Error de validación",
                "Uno o más parámetros de la solicitud no cumplen las reglas de validación",
                "validation-error",
                request
        );
        Map<String, String> paramErrors = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(result -> {
            String paramName = result.getMethodParameter().getParameterName();
            String key = paramName != null ? paramName : "parameter";
            result.getResolvableErrors().forEach(error -> {
                String message = error.getDefaultMessage() != null ? error.getDefaultMessage() : "Parámetro inválido";
                paramErrors.putIfAbsent(key, message);
            });
        });
        problem.setProperty(ERRORS_PROPERTY, paramErrors);
        return problem;
    }

    @ExceptionHandler(ServerWebInputException.class)
    public ProblemDetail handleInputException(
            ServerWebInputException ex,
            ServerHttpRequest request) {
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "Solicitud malformada",
                "El cuerpo o los parámetros de la solicitud no tienen un formato válido",
                "malformed-request",
                request
        );
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail handleResponseStatus(
            ResponseStatusException ex,
            ServerHttpRequest request) {
        HttpStatusCode statusCode = ex.getStatusCode();
        HttpStatus resolved = HttpStatus.resolve(statusCode.value());
        String title = resolved != null ? resolved.getReasonPhrase() : "Error en la solicitud";
        String detail = ex.getReason() != null && !ex.getReason().isBlank()
                ? ex.getReason()
                : "No se pudo procesar la solicitud solicitada";
        return buildProblem(statusCode, title, detail, "request-error", request);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpectedException(
            Exception ex,
            ServerHttpRequest request) {
        log.error("Error interno no controlado en {}: {}", request.getPath().value(), ex.getMessage(), ex);
        return buildProblem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Error interno del servidor",
                "Ocurrió un error interno inesperado",
                "internal-server-error",
                request
        );
    }

    private ProblemDetail buildProblem(
            HttpStatusCode status,
            String title,
            String detail,
            String errorCode,
            ServerHttpRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("https://pulsecheck.dev/errors/" + errorCode));
        problem.setInstance(URI.create(request.getPath().value()));
        problem.setProperty(TIMESTAMP_PROPERTY, clock.instant());
        return problem;
    }
}
