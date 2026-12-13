package com.deepersonal.deepersonal.server.model.domain;

/**
 * One catalog entry as an administrator grants it.
 *
 * @param id model id
 * @param providerId provider id
 * @param providerName provider display name
 * @param displayName model display name
 * @param enabled whether the model is enabled
 */
public record OrgModelSummary(
    String id,
    String providerId,
    String providerName,
    String displayName,
    boolean enabled) {
}
