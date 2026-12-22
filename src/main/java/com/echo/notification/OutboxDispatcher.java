package com.echo.notification;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sends emails from the outbox: claim in one short transaction, send with no transaction open
 * (mail servers can be slow), then record the result.
 *
 * <p>This is "at least once" delivery. An email is never lost, but if the app dies after sending
 * and before recording it, that email goes out again. No system can promise exactly once here.
 */
@Component
public class OutboxDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);
    private static final int BATCH_SIZE = 5;
    private static final Duration LEASE = Duration.ofMinutes(5);

    private final OutboxEmailRepository outbox;
    private final EmailSender sender;
    private final TransactionTemplate transaction;

    public OutboxDispatcher(OutboxEmailRepository outbox, EmailSender sender, TransactionTemplate transaction) {
        this.outbox = outbox;
        this.sender = sender;
        this.transaction = transaction;
    }

    @Scheduled(fixedDelayString = "${app.mail.dispatch-interval}")
    public void sendDueEmails() {
        List<OutboxEmail> claimed = transaction.execute(tx -> {
            List<OutboxEmail> due = outbox.lockDue(Instant.now(), BATCH_SIZE);
            due.forEach(email -> email.claim(LEASE));
            return due;
        });
        for (OutboxEmail email : claimed) {
            try {
                sender.send(email.getRecipient(), email.getSubject(), email.getBody());
            } catch (RuntimeException e) {
                log.warn("Email {} failed on attempt {}", email.getId(), email.getAttempts(), e);
                update(email.getId(), saved -> saved.markFailedAttempt(e.getMessage()));
                continue;
            }
            update(email.getId(), saved -> saved.markSent(sender.keepsBody()));
        }
    }

    private void update(UUID id, Consumer<OutboxEmail> change) {
        transaction.executeWithoutResult(tx -> outbox.findById(id).ifPresent(change));
    }
}
