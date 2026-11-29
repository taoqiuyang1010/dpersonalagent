package com.deepersonal.deepersonal.server.identity.domain;

/**
 * One authenticated local account.
 *
 * @param id stable user id
 * @param orgId owning organization id
 * @param login login name
 * @param displayName display name
 * @param status account status; only {@code ACTIVE} may sign in
 * @param passwordHash Argon2 password hash, or {@code null} for accounts without a local password
 */
public record UserAccount(
    String id,
    String orgId,
    String login,
    String displayName,
    String status,
    String passwordHash) {
}
