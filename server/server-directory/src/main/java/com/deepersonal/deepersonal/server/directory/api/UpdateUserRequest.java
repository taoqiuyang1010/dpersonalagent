package com.deepersonal.deepersonal.server.directory.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Update-user payload.
 *
 * @param displayName display name
 * @param departmentId primary department id
 * @param status ACTIVE, DISABLED, or SUSPENDED
 */
public record UpdateUserRequest(
    @NotBlank @Size(min = 2, max = 100) String displayName,
    @NotBlank String departmentId,
    @NotBlank @Pattern(regexp = "ACTIVE|DISABLED|SUSPENDED") String status) {
}
