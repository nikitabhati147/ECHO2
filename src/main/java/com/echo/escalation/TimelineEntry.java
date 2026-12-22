package com.echo.escalation;

import com.echo.problem.ProblemStatus;
import java.time.Instant;

/** One public history entry. Shows the authority's name but never its email address. */
public record TimelineEntry(ProblemStatus from, ProblemStatus to, String authorityName, String note, Instant at) {

    static TimelineEntry from(EscalationEvent e) {
        String authority = e.getAuthority() == null ? null : e.getAuthority().getName();
        return new TimelineEntry(e.getFromStatus(), e.getToStatus(), authority, e.getNote(), e.getCreatedAt());
    }
}
