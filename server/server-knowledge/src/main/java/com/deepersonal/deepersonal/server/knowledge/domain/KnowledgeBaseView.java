package com.deepersonal.deepersonal.server.knowledge.domain;

import java.time.Instant;

/**
 * Knowledge base returned to clients.
 *
 * @param id base id
 * @param name name
 * @param description description
 * @param visibility sharing scope
 * @param ownerId owner id
 * @param ownerName owner display name
 * @param departmentId department id
 * @param departmentName department name
 * @param documentCount document count
 * @param canEdit whether the caller can edit
 * @param updatedAt update instant
 */
public record KnowledgeBaseView(
    String id,
    String name,
    String description,
    String visibility,
    String ownerId,
    String ownerName,
    String departmentId,
    String departmentName,
    long documentCount,
    boolean canEdit,
    Instant updatedAt) {
}
