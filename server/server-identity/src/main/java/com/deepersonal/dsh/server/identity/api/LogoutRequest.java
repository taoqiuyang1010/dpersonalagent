package com.deepersonal.dsh.server.identity.api;

import jakarta.validation.constraints.NotBlank;

/**
 * Logout payload.
 *
 * @param refreshToken refresh token to revoke
 */
public record LogoutRequest(@NotBlank String refreshToken) {
}
