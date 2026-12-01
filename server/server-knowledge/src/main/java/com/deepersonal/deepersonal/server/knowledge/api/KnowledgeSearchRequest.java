package com.deepersonal.deepersonal.server.knowledge.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Knowledge search payload.
 *
 * @param query search text
 * @param topK result limit
 */
public record KnowledgeSearchRequest(
    @NotBlank @Size(min = 2, max = 500) String query,
    @Min(1) @Max(10) int topK) {
}
