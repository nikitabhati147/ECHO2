package com.echo.common.web;

/** The request is valid but clashes with existing data. Mapped to HTTP 409 by GlobalExceptionHandler. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
