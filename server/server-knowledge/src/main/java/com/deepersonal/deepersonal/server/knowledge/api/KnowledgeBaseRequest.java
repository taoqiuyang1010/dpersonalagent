package com.deepersonal.deepersonal.server.knowledge.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Create or update knowledge base payload.
 *
 * @param name display name
 * @param description optional description
 * @param visibility PRIVATE, DEPARTMENT, ORGANIZATION, or PUBLIC
 */
public record KnowledgeBaseRequest(
    @NotBlank @Size(min = 2, max = 100) String name,
    @Size(max = 500) String description,
    @NotBlank @Pattern(regexp = "PRIVATE|DEPARTMENT|ORGANIZATION|PUBLIC") String visibility) {
}
