package com.echo.problem;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProblemStatusTest {

    @Test
    void movesUpButNeverDown() {
        assertThat(ProblemStatus.OPEN.canMoveTo(ProblemStatus.LEVEL_1)).isTrue();
        assertThat(ProblemStatus.LEVEL_1.canMoveTo(ProblemStatus.LEVEL_2)).isTrue();
        assertThat(ProblemStatus.LEVEL_2.canMoveTo(ProblemStatus.LEVEL_1)).isFalse();
        assertThat(ProblemStatus.OPEN.canMoveTo(ProblemStatus.RESOLVED)).isFalse();
    }

    @Test
    void closedIsFinal() {
        for (ProblemStatus next : ProblemStatus.values()) {
            assertThat(ProblemStatus.CLOSED.canMoveTo(next)).isFalse();
        }
    }
}
