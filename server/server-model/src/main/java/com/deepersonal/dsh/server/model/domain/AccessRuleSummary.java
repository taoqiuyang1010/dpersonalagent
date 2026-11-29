package com.deepersonal.deepersonal.server.model.domain;

import java.time.Instant;

/**
 * One model access rule.
 *
 * @param id rule id
 * @param orgId organization id
 * @param modelId model id
 * @param subjectType {@code USER} or {@code ROLE}
 * @param subjectId user or role id
 * @param tokenQuota optional token quota
 * @param enabled whether the rule is active
 * @param createdAt creation instant
 */
public record AccessRuleSummary(
    String id,
    String orgId,
    String modelId,
    String subjectType,
    String subjectId,
    Long tokenQuota,
    boolean enabled,
    Instant createdAt) {
}
