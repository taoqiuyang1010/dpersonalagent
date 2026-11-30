package com.deepersonal.deepersonal.server.model.api;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Create-model payload.
 *
 * @param upstreamName upstream model name
 * @param displayName display name
 * @param contextWindow context window in tokens
 * @param maxOutputTokens maximum output tokens
 * @param capabilities capability tags
 */
public record CreateModelRequest(
    @NotBlank @Size(max = 200) String upstreamName,
    @NotBlank @Size(max = 200) String displayName,
    @Min(1) int contextWindow,
    @Min(1) int maxOutputTokens,
    @Size(max = 20) List<@NotBlank String> capabilities) {
}
