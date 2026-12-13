package com.deepersonal.deepersonal.server.directory.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Password reset payload.
 *
 * @param password the new password the administrator sets
 */
public record ResetPasswordRequest(
    @NotBlank @Size(min = 8, max = 200) String password) {
}
