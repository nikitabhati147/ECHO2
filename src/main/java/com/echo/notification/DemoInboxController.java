package com.echo.notification;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lets visitors read the emails Echo "sent" and play the authority. The reply links in them are
 * meant to be public here, which is why this endpoint exists only in demo mode.
 */
@RestController
@ConditionalOnProperty(name = "app.mail.mode", havingValue = "demo")
class DemoInboxController {

    private final OutboxEmailRepository outbox;

    DemoInboxController(OutboxEmailRepository outbox) {
        this.outbox = outbox;
    }

    record DemoEmail(UUID id, String to, String subject, String body, Instant createdAt) {
    }

    @GetMapping("/api/v1/demo/inbox")
    List<DemoEmail> inbox() {
        return outbox.findTop20ByOrderByCreatedAtDesc().stream()
                .map(e -> new DemoEmail(e.getId(), e.getRecipient(), e.getSubject(), e.getBody(), e.getCreatedAt()))
                .toList();
    }
}
