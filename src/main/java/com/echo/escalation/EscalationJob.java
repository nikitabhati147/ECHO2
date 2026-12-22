package com.echo.escalation;

import com.echo.problem.ProblemRepository;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Regularly looks for missed deadlines. Deadlines live in the database, not in memory, so nothing
 * is forgotten when the app restarts. Safe on several servers: escalateOverdue locks and re-checks.
 */
@Component
public class EscalationJob {

    private static final Logger log = LoggerFactory.getLogger(EscalationJob.class);
    private static final Limit BATCH = Limit.of(100);

    private final ProblemRepository problems;
    private final EscalationService escalation;

    public EscalationJob(ProblemRepository problems, EscalationService escalation) {
        this.problems = problems;
        this.escalation = escalation;
    }

    @Scheduled(fixedDelayString = "${app.escalation.sweep-interval}")
    public void escalateOverdueProblems() {
        for (UUID id : problems.findOverdueIds(Instant.now(), BATCH)) {
            try {
                escalation.escalateOverdue(id); // its own transaction: one failure doesn't stop the rest
            } catch (RuntimeException e) {
                log.error("Could not escalate problem {}", id, e);
            }
        }
    }
}
