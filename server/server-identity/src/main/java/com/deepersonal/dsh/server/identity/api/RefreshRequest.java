package com.deepersonal.dsh.server.identity.api;

import jakarta.validation.constraints.NotBlank;

/**
 * Refresh payload.
 *
 * @param refreshToken current refresh token
 */
public record RefreshRequest(@NotBlank String refreshToken) {
}
