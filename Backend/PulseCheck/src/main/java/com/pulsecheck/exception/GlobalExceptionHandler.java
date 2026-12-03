package com.pulsecheck.exception;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ServerWebInputException;

import java.net.URI;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private static final String TIMESTAMP_PROPERTY = "timestamp";
    private static final String ERRORS_PROPERTY = "errors";

    private final Clock clock;

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    public ProblemDetail handleEmailAlreadyRegistered(EmailAlreadyRegisteredException ex) {
        return buildProblem(HttpStatus.CONFLICT, "Correo ya registrado", ex.getMessage(), "email-already-registered");
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ProblemDetail handleDuplicateResource(DuplicateResourceException ex) {
        return buildProblem(HttpStatus.CONFLICT, "Recurso duplicado", ex.getMessage(), "duplicate-resource");
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleResourceNotFound(ResourceNotFoundException ex) {
        return buildProblem(HttpStatus.NOT_FOUND, "Recurso no encontrado", ex.getMessage(), "resource-not-found");
    }

    @ExceptionHandler(InvalidUrlException.class)
    public ProblemDetail handleInvalidUrl(InvalidUrlException ex) {
        return buildProblem(HttpStatus.BAD_REQUEST, "URL inválida", ex.getMessage(), "invalid-url");
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentials(InvalidCredentialsException ex) {
        return buildProblem(HttpStatus.UNAUTHORIZED, "No autorizado", ex.getMessage(), "invalid-credentials");
    }

    @ExceptionHandler(InvalidTokenException.class)
    public ProblemDetail handleInvalidToken(InvalidTokenException ex) {
        return buildProblem(HttpStatus.UNAUTHORIZED, "Token inválido", ex.getMessage(), "invalid-token");
    }

    @ExceptionHandler(InvalidResetTokenException.class)
    public ProblemDetail handleInvalidResetToken(InvalidResetTokenException ex) {
        return buildProblem(HttpStatus.BAD_REQUEST, "Token de recuperación inválido", ex.getMessage(), "invalid-reset-token");
    }

    @ExceptionHandler(WebExchangeBindException.class)
    public ProblemDetail handleValidationErrors(WebExchangeBindException ex) {
        ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                "Error de validación",
                "Uno o más campos de la solicitud no cumplen las reglas de validación",
                "validation-error"
        );
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getFieldErrors()) {
            fieldErrors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        problem.setProperty(ERRORS_PROPERTY, fieldErrors);
        return problem;
    }

    @ExceptionHandler(ServerWebInputException.class)
    public ProblemDetail handleInputException(ServerWebInputException ex) {
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "Solicitud malformada",
                "El cuerpo o los parámetros de la solicitud no tienen un formato válido",
                "malformed-request"
        );
    }

    private ProblemDetail buildProblem(HttpStatus status, String title, String detail, String errorCode) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("https://pulsecheck.dev/errors/" + errorCode));
        problem.setProperty(TIMESTAMP_PROPERTY, clock.instant());
        return problem;
    }
}
