package com.deepersonal.deepersonal.server.identity.domain;

import java.time.Instant;

/**
 * One refresh-token record. The raw token is never stored; {@code tokenHash} is its SHA-256 hex digest.
 *
 * @param id record id
 * @param userId owning user id
 * @param deviceName device label supplied at login
 * @param tokenHash SHA-256 hex digest of the raw refresh token
 * @param expiresAt expiry instant
 * @param revokedAt revocation instant, or {@code null}
 * @param createdAt creation instant
 */
public record RefreshToken(
    String id,
    String userId,
    String deviceName,
    String tokenHash,
    Instant expiresAt,
    Instant revokedAt,
    Instant createdAt) {
}
