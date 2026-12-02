package com.pulsecheck.exception;

/**
 * Thrown when a one-time password reset token is invalid, expired, or already consumed.
 */
public class InvalidResetTokenException extends RuntimeException {

    public InvalidResetTokenException(String message) {
        super(message);
    }

    public InvalidResetTokenException(String message, Throwable cause) {
        super(message, cause);
    }
}
