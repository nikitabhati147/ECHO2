package com.echo.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** The default: sends nothing. Emails stay readable in the demo inbox, so nobody real is ever contacted. */
@Component
@ConditionalOnProperty(name = "app.mail.mode", havingValue = "demo")
class DemoEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(DemoEmailSender.class);

    @Override
    public void send(String recipient, String subject, String body) {
        log.info("Demo mode, not really sending: to={} subject={}", recipient, subject);
    }

    @Override
    public boolean keepsBody() {
        return true;
    }
}
