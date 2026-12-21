package com.echo.problem;

/**
 * Lifecycle of a problem. LEVEL_1..3 mean "escalated to that level of authority":
 * 1 = directly responsible party, 2 = local government, 3 = NGOs.
 * Day 3 turns this into an enforced state machine.
 */
public enum ProblemStatus {
    OPEN,
    LEVEL_1,
    LEVEL_2,
    LEVEL_3,
    RESOLVED,
    CLOSED
}
