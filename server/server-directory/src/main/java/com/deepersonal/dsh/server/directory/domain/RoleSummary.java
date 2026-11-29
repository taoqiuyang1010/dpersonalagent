package com.deepersonal.deepersonal.server.directory.domain;

/**
 * One role shown in the admin directory.
 *
 * @param id role id
 * @param orgId organization id
 * @param code stable role code
 * @param name display name
 */
public record RoleSummary(String id, String orgId, String code, String name) {
}
