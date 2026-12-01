package com.deepersonal.deepersonal.server.knowledge.domain;

import java.time.Instant;

/**
 * One knowledge base row.
 *
 * @param id knowledge base id
 * @param orgId organization id
 * @param departmentId owning department id
 * @param ownerId owner user id
 * @param ownerName owner display name
 * @param departmentName department display name
 * @param name knowledge base name
 * @param description optional description
 * @param visibility PRIVATE, DEPARTMENT, ORGANIZATION, or PUBLIC
 * @param status ACTIVE or DELETED
 * @param documentCount non-deleted document count
 * @param updatedAt last update instant
 */
public record KnowledgeBase(
    String id,
    String orgId,
    String departmentId,
    String ownerId,
    String ownerName,
    String departmentName,
    String name,
    String description,
    String visibility,
    String status,
    long documentCount,
    Instant updatedAt) {
}
