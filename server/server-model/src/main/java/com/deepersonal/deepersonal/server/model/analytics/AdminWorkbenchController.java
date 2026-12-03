package com.deepersonal.deepersonal.server.model.analytics;

import java.time.LocalDate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Admin workbench analytics endpoint. */
@RestController
@RequestMapping("/api/admin/v1")
public class AdminWorkbenchController {

  private final WorkbenchService workbench;

  /** @param workbench workbench service */
  public AdminWorkbenchController(WorkbenchService workbench) {
    this.workbench = workbench;
  }

  /**
   * Returns workbench KPIs, trends, departments, and questions.
   *
   * @param from inclusive start date
   * @param to inclusive end date
   * @param jwt administrator token
   * @return workbench view
   */
  @GetMapping("/workbench")
  public WorkbenchDto.WorkbenchView workbench(
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to,
      @AuthenticationPrincipal Jwt jwt) {
    return workbench.view(jwt.getClaimAsString("org_id"), date(from), date(to));
  }

  private static LocalDate date(String value) {
    if (value == null || value.isBlank()) return null;
    try {
      return LocalDate.parse(value);
    } catch (Exception ignored) {
      return null;
    }
  }
}
