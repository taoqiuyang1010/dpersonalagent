package com.deepersonal.deepersonal.server.directory.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * User status payload.
 *
 * @param status one of {@code ACTIVE}, {@code SUSPENDED}, or {@code DISABLED}
 */
public record UpdateUserStatusRequest(
    @NotBlank
    @Pattern(regexp = "ACTIVE|SUSPENDED|DISABLED")
    String status) {
}
