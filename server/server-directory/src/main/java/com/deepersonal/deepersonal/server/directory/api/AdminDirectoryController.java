package com.deepersonal.deepersonal.server.directory.api;

import com.deepersonal.deepersonal.server.directory.application.DirectoryService;
import com.deepersonal.deepersonal.server.directory.domain.PagedResult;
import com.deepersonal.deepersonal.server.directory.domain.RoleSummary;
import com.deepersonal.deepersonal.server.directory.domain.UserSummary;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Admin directory endpoints. */
@RestController
@RequestMapping("/api/admin/v1")
public class AdminDirectoryController {

  private final DirectoryService directoryService;

  /**
   * Creates the controller.
   *
   * @param directoryService directory service
   */
  public AdminDirectoryController(DirectoryService directoryService) {
    this.directoryService = directoryService;
  }

  /**
   * Lists users with optional search, status filter, and pagination.
   *
   * @param query optional search text
   * @param status optional exact status
   * @param page zero-based page index
   * @param size page size
   * @return one page of users
   */
  @GetMapping("/users")
  public PagedResult<UserSummary> users(
      @RequestParam(required = false) String query,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String departmentId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return directoryService.listUsers(query, status, departmentId, page, size);
  }

  /**
   * Lists all roles.
   *
   * @param jwt administrator token
   * @return roles ordered by code
   */
  @GetMapping("/roles")
  public List<RoleSummary> roles(@AuthenticationPrincipal Jwt jwt) {
    return directoryService.listRoles(jwt.getClaimAsString("org_id"));
  }

  /**
   * Creates a custom role.
   *
   * @param request create payload
   * @param jwt administrator token
   * @return the created role
   */
  @PostMapping("/roles")
  @ResponseStatus(HttpStatus.CREATED)
  public RoleSummary createRole(
      @Valid @RequestBody CreateRoleRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return directoryService.createRole(
        jwt.getClaimAsString("org_id"), request.code(), request.name(), request.description());
  }

  /**
   * Updates a role's name and description.
   *
   * @param id role id
   * @param request update payload
   * @param jwt administrator token
   * @return the updated role
   */
  @PutMapping("/roles/{id}")
  public RoleSummary updateRole(
      @PathVariable String id,
      @Valid @RequestBody UpdateRoleRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return directoryService.updateRole(
        jwt.getClaimAsString("org_id"), id, request.name(), request.description());
  }

  /**
   * Deletes an unassigned custom role.
   *
   * @param id role id
   * @param jwt administrator token
   */
  @DeleteMapping("/roles/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteRole(
      @PathVariable String id,
      @AuthenticationPrincipal Jwt jwt) {
    directoryService.deleteRole(jwt.getClaimAsString("org_id"), id);
  }

  /**
   * Create-role payload.
   *
   * @param code stable role code
   * @param name display name
   * @param description optional description
   */
  public record CreateRoleRequest(String code, String name, String description) {
  }

  /**
   * Update-role payload.
   *
   * @param name display name
   * @param description optional description
   */
  public record UpdateRoleRequest(String name, String description) {
  }

  /**
   * Creates a user in the administrator's organization.
   *
   * @param request create payload
   * @param jwt authenticated administrator token
   * @return the created user
   */
  @PostMapping("/users")
  @ResponseStatus(HttpStatus.CREATED)
  public UserSummary createUser(
      @Valid @RequestBody CreateUserRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return directoryService.createUser(
        jwt.getClaimAsString("org_id"),
        request.departmentId(),
        request.login(),
        request.displayName(),
        request.password(),
        request.roleCodes());
  }

  /**
   * Updates a user's display name, department, and active state.
   *
   * @param id user id
   * @param request update payload
   * @return the updated user
   */
  @PutMapping("/users/{id}")
  public UserSummary updateUser(
      @PathVariable String id,
      @Valid @RequestBody UpdateUserRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return directoryService.updateUser(
        jwt.getClaimAsString("org_id"), id, request.displayName(), request.departmentId(), request.status());
  }

  /**
   * Resets a user's password.
   *
   * @param id user id
   * @param request new password payload
   * @param jwt authenticated administrator
   * @return the updated user
   */
  @PostMapping("/users/{id}/password")
  public UserSummary resetPassword(
      @PathVariable String id,
      @Valid @RequestBody ResetPasswordRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return directoryService.resetPassword(jwt.getClaimAsString("org_id"), id, request.password());
  }
  /**
   * Soft-deletes a user while retaining history.
   *
   * @param id user id
   * @param jwt authenticated administrator
   */
  @DeleteMapping("/users/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteUser(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
    directoryService.deleteUser(jwt.getClaimAsString("org_id"), id, jwt.getSubject());
  }

  /**
   * Restores a soft-deleted user.
   *
   * @param id user id
   * @return the restored user
   */
  @PostMapping("/users/{id}/restore")
  public UserSummary restoreUser(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
    return directoryService.restoreUser(jwt.getClaimAsString("org_id"), id);
  }

  /**
   * Updates a user's status.
   *
   * @param id user id
   * @param request status payload
   * @return the updated user
   */
  @PatchMapping("/users/{id}/status")
  public UserSummary updateStatus(
      @PathVariable String id,
      @Valid @RequestBody UpdateUserStatusRequest request) {
    return directoryService.updateStatus(id, request.status());
  }

  /**
   * Lists a user's role codes.
   *
   * @param id user id
   * @return role codes ordered by code
   */
  @GetMapping("/users/{id}/roles")
  public List<String> userRoles(@PathVariable String id) {
    return directoryService.userRoles(id);
  }

  /**
   * Replaces a user's role assignment.
   *
   * @param id user id
   * @param request complete next role set
   * @return assigned role codes ordered by code
   */
  @PutMapping("/users/{id}/roles")
  public List<String> updateUserRoles(
      @PathVariable String id,
      @Valid @RequestBody UpdateUserRolesRequest request) {
    return directoryService.updateUserRoles(id, request.roleCodes());
  }
}
