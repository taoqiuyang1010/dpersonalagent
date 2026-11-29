package com.deepersonal.deepersonal.server.model.domain;

import java.util.List;

/**
 * Model entry returned to clients.
 *
 * @param id model id
 * @param providerName provider display name
 * @param displayName model display name
 * @param contextWindow context window in tokens
 * @param maxOutputTokens maximum output tokens
 * @param capabilities capability tags
 */
public record ClientModel(
    String id,
    String providerName,
    String displayName,
    int contextWindow,
    int maxOutputTokens,
    List<String> capabilities) {
}
