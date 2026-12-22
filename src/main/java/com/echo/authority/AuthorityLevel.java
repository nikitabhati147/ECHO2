package com.echo.authority;

import com.echo.problem.ProblemStatus;

/** The escalation ladder, in order, with the problem status each step corresponds to. */
public enum AuthorityLevel {
    /** The party directly responsible, e.g. the factory owner. */
    DIRECT(ProblemStatus.LEVEL_1),
    /** Local government body. */
    GOVERNMENT(ProblemStatus.LEVEL_2),
    /** NGOs: the last level. */
    NGO(ProblemStatus.LEVEL_3);

    private final ProblemStatus status;

    AuthorityLevel(ProblemStatus status) {
        this.status = status;
    }

    public ProblemStatus status() {
        return status;
    }
}
