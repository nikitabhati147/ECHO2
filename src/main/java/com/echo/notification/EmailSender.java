package com.echo.notification;

public interface EmailSender {

    /** Throws if the email couldn't be handed over; the outbox then retries later. */
    void send(String recipient, String subject, String body);

    /** Whether the outbox should keep the text after sending. Real emails contain a private link, so no. */
    default boolean keepsBody() {
        return false;
    }
}
