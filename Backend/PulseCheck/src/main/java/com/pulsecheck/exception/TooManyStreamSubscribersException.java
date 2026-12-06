package com.pulsecheck.exception;

public class TooManyStreamSubscribersException extends RuntimeException {

    public TooManyStreamSubscribersException(String message) {
        super(message);
    }
}
