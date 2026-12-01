package com.deepersonal.deepersonal.server.directory.domain;

import java.util.List;

/**
 * One department in the organization tree.
 *
 * @param id department id
 * @param parentId parent department id, or {@code null} for the root
 * @param name display name
 * @param code optional stable code
 * @param sortOrder sibling order
 * @param status {@code ACTIVE} or {@code DISABLED}
 * @param memberCount active users directly assigned to this department
 * @param children child departments ordered by sort order and name
 */
public record DepartmentNode(
    String id,
    String parentId,
    String name,
    String code,
    int sortOrder,
    String status,
    long memberCount,
    List<DepartmentNode> children) {
}
