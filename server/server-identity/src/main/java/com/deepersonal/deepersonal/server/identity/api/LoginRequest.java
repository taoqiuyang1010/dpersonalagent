package com.deepersonal.deepersonal.server.identity.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Login payload.
 *
 * @param login login name
 * @param password raw password
 * @param deviceName optional device label
 */
public record LoginRequest(
    @NotBlank @Size(max = 128) String login,
    @NotBlank @Size(max = 200) String password,
    @Size(max = 200) String deviceName) {
}
