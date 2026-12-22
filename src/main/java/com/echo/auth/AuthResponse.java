package com.echo.auth;

/** Returned after register and login. The client sends accessToken back as "Authorization: Bearer ...". */
public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds, UserResponse user) {
}
