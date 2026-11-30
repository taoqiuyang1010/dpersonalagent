package com.deepersonal.deepersonal.server.directory.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Role replacement payload.
 *
 * @param roleCodes complete next role set
 */
public record UpdateUserRolesRequest(
    @Size(min = 1, max = 10) List<@NotBlank String> roleCodes) {
}
