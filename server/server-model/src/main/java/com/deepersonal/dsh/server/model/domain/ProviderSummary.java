package com.deepersonal.deepersonal.server.model.domain;

import java.time.Instant;

/**
 * Provider view returned to the admin console. Secret material is never included.
 *
 * @param id provider id
 * @param orgId organization id
 * @param kind provider kind
 * @param name display name
 * @param baseUrl upstream base URL
 * @param enabled whether the provider is enabled
 * @param hasApiKey whether a key is stored
 * @param createdAt creation instant
 */
public record ProviderSummary(
    String id,
    String orgId,
    String kind,
    String name,
    String baseUrl,
    boolean enabled,
    boolean hasApiKey,
    Instant createdAt) {
}
