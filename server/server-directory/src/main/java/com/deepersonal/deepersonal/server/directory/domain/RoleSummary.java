package com.deepersonal.deepersonal.server.directory.domain;

/**
 * One role shown in the admin directory.
 *
 * @param id role id
 * @param orgId organization id
 * @param code stable role code
 * @param name display name
 * @param description optional description
 * @param builtIn whether the role is a protected built-in role
 * @param userCount number of assigned users
 */
public record RoleSummary(
    String id,
    String orgId,
    String code,
    String name,
    String description,
    boolean builtIn,
    long userCount) {
}
