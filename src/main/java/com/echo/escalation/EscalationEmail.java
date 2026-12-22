package com.echo.escalation;

import com.echo.notification.OutboxEmail;
import com.echo.problem.Problem;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Writes the one email an authority gets, summing up everyone's voices. */
final class EscalationEmail {

    private static final DateTimeFormatter DEADLINE =
            DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm 'UTC'", Locale.ENGLISH).withZone(ZoneOffset.UTC);

    private EscalationEmail() {
    }

    static OutboxEmail compose(Problem problem, String reason, String replyLink) {
        // Line breaks in a subject could smuggle in extra email headers.
        String title = problem.getTitle().replaceAll("\\s+", " ");
        String subject = "[Echo] %d people need your help: %s".formatted(problem.getVoiceCount(), title);
        String body = """
                Hello %s,

                %d people have voiced a problem in %s on Echo.

                Problem: %s
                Category: %s

                What was reported (written by a member of the public, not checked by Echo):
                %s

                Why you are receiving this: %s.

                Please reply by %s:
                %s

                If there is no reply by then, the problem moves on to the next level.
                """.formatted(
                problem.getCurrentAuthority().getName(), problem.getVoiceCount(), problem.getLocality(),
                title, problem.getCategory().name().toLowerCase(Locale.ROOT), problem.getDescription(),
                reason, DEADLINE.format(problem.getRespondBy()), replyLink);
        return new OutboxEmail(problem.getCurrentAuthority().getEmail(), subject, body);
    }
}
