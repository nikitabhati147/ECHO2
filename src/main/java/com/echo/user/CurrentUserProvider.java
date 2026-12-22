package com.echo.user;

/**
 * Answers "who is making this request?".
 *
 * <p>Code that needs the current user depends on this interface, not on how users are identified.
 * The implementation (see com.echo.auth) reads the user id from the verified JWT.
 */
public interface CurrentUserProvider {

    User requireCurrentUser();
}
