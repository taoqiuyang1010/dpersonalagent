package com.deepersonal.deepersonal.server.directory.domain;

import java.time.Instant;

/**
 * One user shown in the admin directory.
 *
 * @param id user id
 * @param orgId organization id
 * @param login login name
 * @param displayName display name
 * @param status account status
 * @param createdAt creation instant
 */
public record UserSummary(
    String id,
    String orgId,
    String login,
    String displayName,
    String status,
    Instant createdAt) {
}
