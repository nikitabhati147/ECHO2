package com.echo.notification;

public enum EmailStatus {
    PENDING,
    SENT,
    /** Gave up after too many attempts. */
    FAILED
}
