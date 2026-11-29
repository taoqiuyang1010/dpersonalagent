package com.deepersonal.deepersonal.server.model.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Create-provider payload.
 *
 * @param name display name
 * @param kind provider kind
 * @param baseUrl upstream base URL
 * @param apiKey raw API key
 * @param enabled enabled flag
 */
public record CreateProviderRequest(
    @NotBlank @Size(max = 200) String name,
    @NotBlank String kind,
    @NotBlank @Size(max = 500) String baseUrl,
    @NotBlank @Size(max = 1000) String apiKey,
    Boolean enabled) {
}
