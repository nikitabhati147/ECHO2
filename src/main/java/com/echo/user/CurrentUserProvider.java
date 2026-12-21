package com.echo.user;

/**
 * Answers "who is making this request?".
 *
 * <p>Code that needs the current user depends on this interface, not on how users are identified.
 * Today a demo implementation answers; on Day 2 a Spring Security (JWT) implementation replaces it
 * without any change to the callers.
 */
public interface CurrentUserProvider {

    User requireCurrentUser();
}
