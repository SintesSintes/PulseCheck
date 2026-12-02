package com.pulsecheck.exception;

/**
 * Thrown when login credentials do not match an active user account.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Credenciales inválidas");
    }
}
