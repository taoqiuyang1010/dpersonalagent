package com.deepersonal.deepersonal.server.directory.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Create-user payload.
 *
 * @param login login name
 * @param displayName display name
 * @param password initial password
 * @param departmentId primary department id
 * @param roleCodes requested role codes; empty assigns {@code USER}
 */
public record CreateUserRequest(
    @NotBlank @Size(max = 128) String login,
    @NotBlank @Size(max = 200) String displayName,
    @NotBlank @Size(min = 8, max = 200) String password,
    @NotBlank String departmentId,
    @Size(max = 10) List<@NotBlank String> roleCodes) {
}
