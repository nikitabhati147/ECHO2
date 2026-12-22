package com.echo.escalation;

import com.echo.authority.Authority;
import com.echo.authority.AuthorityLevel;
import com.echo.authority.AuthorityRepository;
import com.echo.common.web.ConflictException;
import com.echo.common.web.NotFoundException;
import com.echo.notification.OutboxEmail;
import com.echo.notification.OutboxEmailRepository;
import com.echo.problem.Problem;
import com.echo.problem.ProblemRepository;
import com.echo.problem.ProblemResponse;
import com.echo.problem.ProblemStatus;
import com.echo.user.CurrentUserProvider;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.domain.Limit;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Moves problems up the ladder. Each move changes the problem, writes a history event and queues the
 * email in ONE transaction, so there is never a move without its email or an email without its move.
 *
 * <p>Every method works on a locked problem row. If a deadline, a reply and a voice arrive together,
 * they run one after another, and each re-checks the state it finds.
 */
@Service
@EnableConfigurationProperties(EscalationProperties.class)
public class EscalationService {

    private static final Logger log = LoggerFactory.getLogger(EscalationService.class);

    private final ProblemRepository problems;
    private final AuthorityRepository authorities;
    private final EscalationEventRepository events;
    private final OutboxEmailRepository outbox;
    private final CurrentUserProvider currentUser;
    private final EscalationProperties properties;

    public EscalationService(ProblemRepository problems, AuthorityRepository authorities,
                             EscalationEventRepository events, OutboxEmailRepository outbox,
                             CurrentUserProvider currentUser, EscalationProperties properties) {
        this.problems = problems;
        this.authorities = authorities;
        this.events = events;
        this.outbox = outbox;
        this.currentUser = currentUser;
        this.properties = properties;
    }

    /**
     * Called after a voice was counted, in the same transaction. Changing the count already locked the
     * row, so of several simultaneous voices exactly one sees OPEN with enough voices.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void onVoiceAdded(Problem problem) {
        if (problem.getStatus() != ProblemStatus.OPEN || problem.getVoiceCount() < properties.voiceThreshold()) {
            return;
        }
        if (!moveUp(problem, problem.getVoiceCount() + " people have voiced this problem")) {
            // Stays OPEN, so the next voice tries again.
            log.warn("No verified authority for problem {}", problem.getId());
        }
    }

    /** @return true if the problem moved, false if it was no longer overdue by the time we locked it */
    @Transactional
    public boolean escalateOverdue(UUID problemId) {
        Problem problem = problems.findLockedById(problemId).orElse(null);
        if (problem == null || !problem.isOverdue(Instant.now())) {
            return false;
        }
        String reason = problem.getAcknowledgedAt() == null
                ? "No reply before the deadline"
                : "Acknowledged, but not resolved before the deadline";
        if (!moveUp(problem, reason)) {
            ProblemStatus from = problem.getStatus();
            problem.close();
            record(problem, from, reason + ". There is no higher level to contact");
        }
        return true;
    }

    @Transactional(readOnly = true)
    public ReplyPageResponse replyPage(String token) {
        return problems.findByResponseTokenHash(ResponseToken.hash(token))
                .map(ReplyPageResponse::from)
                .orElseThrow(EscalationService::linkNotActive);
    }

    @Transactional
    public void reply(String token, ReplyRequest request) {
        Problem problem = problems.findLockedByResponseTokenHash(ResponseToken.hash(token))
                .orElseThrow(EscalationService::linkNotActive);
        ProblemStatus from = problem.getStatus();
        switch (request.action()) {
            case ACKNOWLEDGE -> {
                if (problem.getAcknowledgedAt() != null) {
                    throw new ConflictException("This problem has already been acknowledged");
                }
                problem.acknowledge(Instant.now().plus(properties.resolutionWindow()));
                record(problem, from, "Acknowledged: " + request.message().trim());
            }
            case RESOLVE -> {
                problem.resolve();
                record(problem, from, "Marked as resolved: " + request.message().trim());
            }
        }
    }

    /** The person who reported a problem can reject a false "resolved". It then goes to the next level. */
    @Transactional
    public ProblemResponse dispute(UUID problemId, String reason) {
        UUID userId = currentUser.requireCurrentUser().getId();
        Problem problem = problems.findLockedById(problemId)
                .orElseThrow(() -> new NotFoundException("Problem", problemId));
        if (!problem.getAuthor().getId().equals(userId)) {
            throw new AccessDeniedException("Only the author can dispute a resolution");
        }
        if (problem.getStatus() != ProblemStatus.RESOLVED) {
            throw new ConflictException("Only a resolved problem can be disputed");
        }
        if (!moveUp(problem, "The reporter says it isn't fixed: " + reason.trim())) {
            throw new ConflictException("There is no higher level to contact");
        }
        return ProblemResponse.from(problem);
    }

    @Transactional(readOnly = true)
    public List<TimelineEntry> timeline(UUID problemId) {
        if (!problems.existsById(problemId)) {
            throw new NotFoundException("Problem", problemId);
        }
        return events.findByProblemIdOrderByCreatedAt(problemId).stream().map(TimelineEntry::from).toList();
    }

    /** Hands the problem to the next level that has a matching authority. False if there is none. */
    private boolean moveUp(Problem problem, String reason) {
        for (AuthorityLevel level : AuthorityLevel.values()) {
            if (problem.getCurrentAuthority() != null
                    && level.compareTo(problem.getCurrentAuthority().getLevel()) <= 0) {
                continue;
            }
            List<Authority> match = authorities.findBestMatches(
                    level, problem.getCategory(), problem.getLocality(), Limit.of(1));
            if (!match.isEmpty()) {
                assign(problem, match.getFirst(), reason);
                return true;
            }
        }
        return false;
    }

    private void assign(Problem problem, Authority authority, String reason) {
        ProblemStatus from = problem.getStatus();
        String token = ResponseToken.generate();
        // A new token replaces the old one, so the previous authority's link stops working.
        problem.escalateTo(authority, Instant.now().plus(properties.responseWindow()), ResponseToken.hash(token));
        record(problem, from, reason);
        outbox.save(EscalationEmail.compose(problem, reason, properties.publicUrl() + "/respond.html#" + token));
        log.info("Problem {} moved {} -> {}", problem.getId(), from, problem.getStatus());
    }

    private void record(Problem problem, ProblemStatus from, String note) {
        events.save(new EscalationEvent(problem, problem.getCurrentAuthority(), from, problem.getStatus(), note));
    }

    private static NotFoundException linkNotActive() {
        return new NotFoundException("This reply link is no longer active");
    }
}
