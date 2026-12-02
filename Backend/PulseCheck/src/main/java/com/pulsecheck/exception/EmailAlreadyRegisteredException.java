package com.pulsecheck.exception;

/**
 * Thrown when attempting to register an email address that already exists.
 */
public class EmailAlreadyRegisteredException extends RuntimeException {

    public EmailAlreadyRegisteredException(String email) {
        super("El correo electrónico ya se encuentra registrado: " + email);
    }
}
