package com.echo.problem;

import java.util.Set;

/**
 * The state machine for a problem. LEVEL_1..3 mean "waiting for that level of authority":
 * 1 = directly responsible party, 2 = local government, 3 = NGOs.
 *
 * <p>Problems only move up, and a level is skipped when it has no matching authority.
 * RESOLVED can move up again if the person who reported it says it isn't really fixed.
 */
public enum ProblemStatus {
    OPEN,
    LEVEL_1,
    LEVEL_2,
    LEVEL_3,
    RESOLVED,
    CLOSED;

    public boolean canMoveTo(ProblemStatus next) {
        return allowedNext().contains(next);
    }

    /** No more voices are accepted once a problem is finished. */
    public boolean isFinished() {
        return this == RESOLVED || this == CLOSED;
    }

    private Set<ProblemStatus> allowedNext() {
        return switch (this) {
            case OPEN -> Set.of(LEVEL_1, LEVEL_2, LEVEL_3);
            case LEVEL_1 -> Set.of(LEVEL_2, LEVEL_3, RESOLVED, CLOSED);
            case LEVEL_2 -> Set.of(LEVEL_3, RESOLVED, CLOSED);
            case LEVEL_3 -> Set.of(RESOLVED, CLOSED);
            case RESOLVED -> Set.of(LEVEL_2, LEVEL_3);
            case CLOSED -> Set.of();
        };
    }
}
