package com.deepersonal.deepersonal.server.directory.api;

import com.deepersonal.deepersonal.server.directory.application.DepartmentService;
import com.deepersonal.deepersonal.server.directory.domain.DepartmentNode;
import com.deepersonal.deepersonal.server.directory.domain.DepartmentSummary;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Admin department tree endpoints. */
@RestController
@RequestMapping("/api/admin/v1/departments")
public class AdminDepartmentController {

  private final DepartmentService departments;

  /**
   * Creates the controller.
   *
   * @param departments department service
   */
  public AdminDepartmentController(DepartmentService departments) {
    this.departments = departments;
  }

  /**
   * Returns the current organization's department tree.
   *
   * @param jwt authenticated administrator
   * @return root nodes
   */
  @GetMapping
  public List<DepartmentNode> tree(@AuthenticationPrincipal Jwt jwt) {
    return departments.tree(jwt.getClaimAsString("org_id"));
  }

  /**
   * Creates a department.
   *
   * @param request payload
   * @param jwt authenticated administrator
   * @return created department
   */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public DepartmentSummary create(
      @Valid @RequestBody DepartmentRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return departments.create(
        jwt.getClaimAsString("org_id"),
        request.name(), request.parentId(), request.code(), request.sortOrder(), request.status());
  }

  /**
   * Updates a department.
   *
   * @param id department id
   * @param request payload
   * @param jwt authenticated administrator
   * @return updated department
   */
  @PutMapping("/{id}")
  public DepartmentSummary update(
      @PathVariable String id,
      @Valid @RequestBody DepartmentRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return departments.update(
        jwt.getClaimAsString("org_id"), id,
        request.name(), request.parentId(), request.code(), request.sortOrder(), request.status());
  }

  /**
   * Deletes an empty department.
   *
   * @param id department id
   * @param jwt authenticated administrator
   */
  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
    departments.delete(jwt.getClaimAsString("org_id"), id);
  }
}
