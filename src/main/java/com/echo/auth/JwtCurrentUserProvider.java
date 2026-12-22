package com.echo.auth;

import com.echo.user.CurrentUserProvider;
import com.echo.user.User;
import com.echo.user.UserRepository;
import java.util.UUID;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/** Reads the user id from the JWT that Spring Security has already verified for this request. */
@Component
class JwtCurrentUserProvider implements CurrentUserProvider {

    private final UserRepository users;

    JwtCurrentUserProvider(UserRepository users) {
        this.users = users;
    }

    @Override
    public User requireCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwt)) {
            throw new InsufficientAuthenticationException("No authenticated user");
        }
        // The token can outlive the account, so the user must still exist.
        return users.findById(UUID.fromString(jwt.getName()))
                .orElseThrow(() -> new InsufficientAuthenticationException("User no longer exists"));
    }
}
