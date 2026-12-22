package com.echo.common.web;

/** Thrown when a requested resource doesn't exist. Mapped to HTTP 404 by GlobalExceptionHandler. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }

    public NotFoundException(String resource, Object id) {
        super(resource + " " + id + " not found");
    }
}
