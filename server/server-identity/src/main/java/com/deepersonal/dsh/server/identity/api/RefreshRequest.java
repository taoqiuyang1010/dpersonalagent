package com.deepersonal.deepersonal.server.identity.api;

import jakarta.validation.constraints.NotBlank;

/**
 * Refresh payload.
 *
 * @param refreshToken current refresh token
 */
public record RefreshRequest(@NotBlank String refreshToken) {
}
