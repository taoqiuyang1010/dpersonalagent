package com.deepersonal.deepersonal.server.directory.domain;

/**
 * One department row with its direct member count.
 *
 * @param id department id
 * @param parentId parent department id, or {@code null} for the root
 * @param name display name
 * @param code optional stable code
 * @param sortOrder sibling order
 * @param status {@code ACTIVE} or {@code DISABLED}
 * @param memberCount active users directly assigned to this department
 */
public record DepartmentSummary(
    String id,
    String parentId,
    String name,
    String code,
    int sortOrder,
    String status,
    long memberCount) {
}
