package com.deepersonal.deepersonal.server.model.domain;

import java.time.Instant;
import java.util.List;

/**
 * Model catalog entry returned to the admin console.
 *
 * @param id model id
 * @param providerId owning provider id
 * @param upstreamName upstream model name
 * @param displayName display name
 * @param contextWindow context window in tokens
 * @param maxOutputTokens maximum output tokens
 * @param capabilities capability tags
 * @param enabled whether the model is enabled
 * @param createdAt creation instant
 */
public record ModelSummary(
    String id,
    String providerId,
    String upstreamName,
    String displayName,
    int contextWindow,
    int maxOutputTokens,
    List<String> capabilities,
    boolean enabled,
    Instant createdAt) {
}
