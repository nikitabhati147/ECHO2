package com.echo.user;

import org.springframework.stereotype.Component;

/**
 * TEMPORARY (Day 1 only): treats every request as coming from the seeded demo user.
 * Replaced by a JWT-backed implementation when authentication is added.
 */
@Component
class DemoCurrentUserProvider implements CurrentUserProvider {

    static final String DEMO_EMAIL = "demo@echo.local";

    private final UserRepository users;

    DemoCurrentUserProvider(UserRepository users) {
        this.users = users;
    }

    @Override
    public User requireCurrentUser() {
        return users.findByEmail(DEMO_EMAIL)
                .orElseThrow(() -> new IllegalStateException(
                        "Demo user missing: run with the 'dev' profile so seed data is loaded"));
    }
}
