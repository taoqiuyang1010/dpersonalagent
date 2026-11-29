package com.deepersonal.deepersonal.server.identity.api;

/**
 * Admin login or refresh response. The refresh token travels only in an HttpOnly cookie.
 *
 * @param accessToken short-lived JWT for the {@code Authorization} header
 * @param expiresIn access-token lifetime in seconds
 * @param user authenticated administrator
 */
public record AdminTokenResponse(String accessToken, long expiresIn, AdminUser user) {
}
