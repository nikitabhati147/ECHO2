package com.echo.auth;

import com.echo.user.Role;
import com.echo.user.User;
import java.util.UUID;

/** The logged-in user's own account details. Has no password field, so the hash can't leak. */
public record UserResponse(UUID id, String email, String displayName, Role role) {

    static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole());
    }
}
