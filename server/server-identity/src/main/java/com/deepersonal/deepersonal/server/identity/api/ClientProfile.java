package com.deepersonal.deepersonal.server.identity.api;

/**
 * Authenticated desktop user profile.
 *
 * @param id user id
 * @param login login name
 * @param displayName display name shown by clients
 * @param orgId organization id
 */
public record ClientProfile(String id, String login, String displayName, String orgId) {
}
