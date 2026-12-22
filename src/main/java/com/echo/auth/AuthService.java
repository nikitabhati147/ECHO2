package com.echo.auth;

import com.echo.common.web.ConflictException;
import com.echo.user.Role;
import com.echo.user.User;
import com.echo.user.UserRepository;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Not @Transactional on purpose: hashing a password is slow, and a transaction would hold a
 * database connection the whole time. Each repository call runs in its own short transaction.
 */
@Service
class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;
    private final String dummyHash;

    AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokens) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.dummyHash = passwordEncoder.encode("no-such-user");
    }

    AuthResponse register(RegisterRequest request) {
        if (users.findByEmail(User.normalizeEmail(request.email())).isPresent()) {
            throw emailTaken();
        }
        User user = new User(
                request.email(),
                request.displayName().trim(),
                passwordEncoder.encode(request.password()),
                Role.USER);
        try {
            user = users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Two sign-ups with the same email at the same moment: the UNIQUE constraint stopped the second.
            throw emailTaken();
        }
        log.info("User registered id={}", user.getId());
        return tokens.issueFor(user);
    }

    AuthResponse login(LoginRequest request) {
        Optional<User> user = users.findByEmail(User.normalizeEmail(request.email()));
        // Always do the slow hash check, even for an unknown email. Otherwise a fast answer
        // would reveal which emails have accounts.
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);
        if (user.isEmpty() || !passwordMatches) {
            throw new BadCredentialsException("Invalid email or password");
        }
        return tokens.issueFor(user.get());
    }

    private static ConflictException emailTaken() {
        return new ConflictException("An account with this email already exists");
    }
}
