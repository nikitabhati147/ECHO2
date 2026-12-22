package com.echo.notification;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OutboxEmailRepository extends JpaRepository<OutboxEmail, UUID> {

    /** SKIP LOCKED: if two servers look at the same time, each gets different emails instead of waiting. */
    @Query(nativeQuery = true, value = """
            SELECT * FROM outbox_emails
            WHERE status = 'PENDING' AND next_attempt_at <= :now
            ORDER BY next_attempt_at
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """)
    List<OutboxEmail> lockDue(Instant now, int batchSize);

    List<OutboxEmail> findTop20ByOrderByCreatedAtDesc();
}
