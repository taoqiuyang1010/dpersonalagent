package com.deepersonal.deepersonal.server.directory.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Create or update department payload.
 *
 * @param name display name
 * @param parentId parent id, or null for the root
 * @param code optional stable code
 * @param sortOrder sibling order
 * @param status ACTIVE or DISABLED
 */
public record DepartmentRequest(
    @NotBlank @Size(min = 2, max = 100) String name,
    String parentId,
    @Size(max = 50) String code,
    @Min(0) @Max(100000) int sortOrder,
    @Pattern(regexp = "ACTIVE|DISABLED") String status) {
}
