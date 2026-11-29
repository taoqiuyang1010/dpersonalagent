package com.deepersonal.deepersonal.server.model.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Update-provider payload.
 *
 * @param name display name
 * @param kind provider kind
 * @param baseUrl upstream base URL
 * @param apiKey new API key, or blank to keep the current key
 * @param enabled enabled flag, or null to keep the current flag
 */
public record UpdateProviderRequest(
    @NotBlank @Size(max = 200) String name,
    @NotBlank String kind,
    @NotBlank @Size(max = 500) String baseUrl,
    @Size(max = 1000) String apiKey,
    Boolean enabled) {
}
