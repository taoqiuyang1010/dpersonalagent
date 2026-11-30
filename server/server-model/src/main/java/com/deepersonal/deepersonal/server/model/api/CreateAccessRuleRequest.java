package com.deepersonal.deepersonal.server.model.api;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Create-access-rule payload.
 *
 * @param modelId model id
 * @param subjectType {@code USER} or {@code ROLE}
 * @param subjectId user id or role code
 * @param tokenQuota optional token quota
 */
public record CreateAccessRuleRequest(
    @NotBlank String modelId,
    @NotBlank String subjectType,
    @NotBlank @Size(max = 64) String subjectId,
    @Min(0) Long tokenQuota) {
}
