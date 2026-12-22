package com.echo.auth;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;

/** Has no role field on purpose: nobody can register themselves as an admin. */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 2, max = 80) String displayName,
        @NotBlank @Size(min = 8, max = 72) String password) {

    /** BCrypt only handles 72 bytes, and one emoji or Hindi letter takes several bytes. */
    @AssertTrue(message = "password is too long")
    boolean isPasswordWithinByteLimit() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    /** Records print every field by default. Keep the password out of logs. */
    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + ", displayName=" + displayName + "]";
    }
}
