package com.deepersonal.deepersonal.server.model.analytics;

import java.time.LocalDate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Signed-in user's personal workbench. */
@RestController
@RequestMapping("/api/v1")
public class WorkbenchController {

  private final WorkbenchService workbench;

  /** @param workbench workbench service */
  public WorkbenchController(WorkbenchService workbench) {
    this.workbench = workbench;
  }

  /**
   * Returns the signed-in user's workbench data.
   *
   * @param from inclusive start date
   * @param to inclusive end date
   * @param jwt authenticated user
   * @return personal workbench view
   */
  @GetMapping("/workbench")
  public WorkbenchDto.WorkbenchView workbench(
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to,
      @AuthenticationPrincipal Jwt jwt) {
    return workbench.view(
        jwt.getClaimAsString("org_id"), date(from), date(to), jwt.getSubject());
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
