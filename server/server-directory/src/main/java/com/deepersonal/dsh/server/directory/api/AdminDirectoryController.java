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
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return directoryService.listUsers(query, status, page, size);
  }

  /**
   * Lists all roles.
   *
   * @return roles ordered by code
   */
  @GetMapping("/roles")
  public List<RoleSummary> roles() {
    return directoryService.listRoles();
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
        request.login(),
        request.displayName(),
        request.password(),
        request.roleCodes());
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
