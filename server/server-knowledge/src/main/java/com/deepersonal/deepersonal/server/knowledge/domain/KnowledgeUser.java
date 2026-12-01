package com.deepersonal.deepersonal.server.knowledge.domain;

/**
 * Authenticated knowledge actor.
 *
 * @param id user id
 * @param orgId organization id
 * @param departmentId primary department id
 * @param admin whether the user has the ADMIN role
 */
public record KnowledgeUser(String id, String orgId, String departmentId, boolean admin) {
}
