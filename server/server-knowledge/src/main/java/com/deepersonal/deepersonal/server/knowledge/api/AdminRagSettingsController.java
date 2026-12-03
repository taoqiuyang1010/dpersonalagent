package com.deepersonal.deepersonal.server.knowledge.api;

import com.deepersonal.deepersonal.server.knowledge.application.RagSettingsService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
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
    String orgId = org(jwt);
    RagSettingsService.EmbeddingConfig embedding = settings.embedding(orgId);
    return new RagSettingsView(
        settings.threshold(orgId), embedding.model(), embedding.dimensions(), embedding.enabled());
  }

  /**
   * Updates settings. Omitted embedding fields keep their current values.
   *
   * @param request new settings
   * @param jwt authenticated admin
   * @return settings
   */
  @PutMapping
  public RagSettingsView update(
      @Valid @RequestBody RagSettingsRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    String orgId = org(jwt);
    if (request.threshold() != null) settings.setThreshold(orgId, request.threshold());
    if (request.embeddingModel() != null) {
      RagSettingsService.EmbeddingConfig current = settings.embedding(orgId);
      settings.setEmbedding(
          orgId,
          request.embeddingModel(),
          request.embeddingDimensions() == null ? current.dimensions() : request.embeddingDimensions(),
          request.embeddingEnabled() == null ? current.enabled() : request.embeddingEnabled());
    }
    return get(jwt);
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
   * @param embeddingModel embedding model id
   * @param embeddingDimensions vector dimensions
   * @param embeddingEnabled whether embedding is enabled
   */
  public record RagSettingsView(
      double threshold,
      String embeddingModel,
      int embeddingDimensions,
      boolean embeddingEnabled) {
  }

  /**
   * Editable RAG settings.
   *
   * @param threshold relevance threshold, null to keep
   * @param embeddingModel embedding model, null to keep
   * @param embeddingDimensions vector dimensions, null to keep
   * @param embeddingEnabled embedding enabled flag, null to keep
   */
  public record RagSettingsRequest(
      @DecimalMin("0.0") @DecimalMax("1.0") Double threshold,
      @Size(max = 200) String embeddingModel,
      @Min(1) @Max(8192) Integer embeddingDimensions,
      Boolean embeddingEnabled) {
  }
}
