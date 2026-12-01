package com.deepersonal.deepersonal.server.directory.domain;

import java.time.Instant;

/**
 * One user shown in the admin directory.
 *
 * @param id user id
 * @param orgId organization id
 * @param departmentId primary department id, or null for legacy rows
 * @param login login name
 * @param displayName display name
 * @param status account status: ACTIVE, DISABLED, or DELETED
 * @param createdAt creation instant
 */
public record UserSummary(
    String id,
    String orgId,
    String departmentId,
    String login,
    String displayName,
    String status,
    Instant createdAt) {
}
