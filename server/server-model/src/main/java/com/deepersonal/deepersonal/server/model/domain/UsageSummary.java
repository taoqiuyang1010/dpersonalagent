package com.deepersonal.deepersonal.server.model.domain;

import java.time.Instant;

/**
 * One usage row for the admin monitoring view.
 *
 * @param userId user id
 * @param login user login
 * @param displayName user display name
 * @param modelId model id
 * @param modelDisplayName model display name
 * @param promptTokens prompt tokens
 * @param completionTokens completion tokens
 * @param totalTokens total tokens
 * @param requestCount request count
 * @param updatedAt last update instant
 */
public record UsageSummary(
    String userId,
    String login,
    String displayName,
    String modelId,
    String modelDisplayName,
    long promptTokens,
    long completionTokens,
    long totalTokens,
    long requestCount,
    Instant updatedAt) {
}
