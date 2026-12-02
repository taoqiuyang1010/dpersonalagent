package com.deepersonal.deepersonal.server.knowledge.api;

import com.deepersonal.deepersonal.server.knowledge.application.RagSettingsService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin RAG settings for one organization. */
@RestController
@RequestMapping("/api/admin/v1/knowledge/rag-settings")
public class AdminRagSettingsController {

  private final RagSettingsService settings;

  /**
   * Creates the controller.
   *
   * @param settings RAG settings service
   */
  public AdminRagSettingsController(RagSettingsService settings) {
    this.settings = settings;
  }

  /**
   * Reads the current settings.
   *
   * @param jwt authenticated admin
   * @return settings
   */
  @GetMapping
  public RagSettingsView get(@AuthenticationPrincipal Jwt jwt) {
    return new RagSettingsView(settings.threshold(org(jwt)));
  }

  /**
   * Updates the threshold.
   *
   * @param request new threshold
   * @param jwt authenticated admin
   * @return settings
   */
  @PutMapping
  public RagSettingsView update(
      @Valid @RequestBody RagSettingsRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    settings.setThreshold(org(jwt), request.threshold());
    return new RagSettingsView(settings.threshold(org(jwt)));
  }

  private static String org(Jwt jwt) {
    String orgId = jwt.getClaimAsString("org_id");
    if (orgId == null || orgId.isBlank()) throw new IllegalStateException("缺少组织身份");
    return orgId;
  }

  /**
   * RAG settings returned to the admin console.
   *
   * @param threshold relevance threshold
   */
  public record RagSettingsView(double threshold) {
  }

  /**
   * Editable RAG settings.
   *
   * @param threshold relevance threshold
   */
  public record RagSettingsRequest(
      @DecimalMin("0.0") @DecimalMax("1.0") double threshold) {
  }
}
