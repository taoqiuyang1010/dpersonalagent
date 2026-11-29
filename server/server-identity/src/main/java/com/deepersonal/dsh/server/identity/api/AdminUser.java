package com.deepersonal.deepersonal.server.identity.api;

/**
 * Administrator identity returned to the admin SPA.
 *
 * @param id user id
 * @param login login name
 * @param orgId organization id
 */
public record AdminUser(String id, String login, String orgId) {
}
