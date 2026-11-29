package com.deepersonal.deepersonal.server.identity.application;

/**
 * One issued token pair.
 *
 * @param accessToken short-lived JWT
 * @param refreshToken opaque rotating refresh token
 * @param tokenType always {@code Bearer}
 * @param expiresIn access-token lifetime in seconds
 */
public record TokenPair(String accessToken, String refreshToken, String tokenType, long expiresIn) {
}
