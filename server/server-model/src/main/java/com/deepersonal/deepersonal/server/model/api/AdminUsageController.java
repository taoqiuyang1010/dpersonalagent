package com.deepersonal.deepersonal.server.model.api;

import com.deepersonal.deepersonal.server.model.application.ModelUsageService;
import com.deepersonal.deepersonal.server.model.domain.UsageSummary;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Admin usage monitoring endpoint. */
@RestController
@RequestMapping("/api/admin/v1")
public class AdminUsageController {

  private final ModelUsageService usageService;

  /**
   * Creates the controller.
   *
   * @param usageService usage service
   */
  public AdminUsageController(ModelUsageService usageService) {
    this.usageService = usageService;
  }

  /**
   * Lists usage rows for the administrator's organization.
   *
   * @param query optional user login or display-name search
   * @param modelId optional model id
   * @param limit row limit
   * @param from optional inclusive start date (YYYY-MM-DD)
   * @param to optional inclusive end date (YYYY-MM-DD)
   * @param jwt administrator token
   * @return usage rows ordered by total tokens
   */
  @GetMapping("/usage")
  public List<UsageSummary> usage(
      @RequestParam(required = false) String query,
      @RequestParam(required = false) String modelId,
      @RequestParam(defaultValue = "100") int limit,
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to,
      @AuthenticationPrincipal Jwt jwt) {
    return usageService.listUsage(
        jwt.getClaimAsString("org_id"), query, modelId, limit, parseDate(from), parseDate(to));
  }

  private static java.time.LocalDate parseDate(String value) {
    if (value == null || value.isBlank()) return null;
    try {
      return java.time.LocalDate.parse(value);
    } catch (Exception ignored) {
      return null;
    }
  }
}
