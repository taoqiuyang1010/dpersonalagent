package com.deepersonal.deepersonal.server.knowledge.api;

import com.deepersonal.deepersonal.server.knowledge.application.KnowledgeReindexService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin-triggered embedding index rebuild. */
@RestController
@RequestMapping("/api/admin/v1/knowledge/reindex")
public class AdminKnowledgeReindexController {

  private final KnowledgeReindexService reindex;

  /**
   * Creates the controller.
   *
   * @param reindex reindex service
   */
  public AdminKnowledgeReindexController(KnowledgeReindexService reindex) {
    this.reindex = reindex;
  }

  /**
   * Starts a rebuild.
   *
   * @param jwt authenticated admin
   * @return current progress
   */
  @PostMapping
  public KnowledgeReindexService.ReindexProgress start(@AuthenticationPrincipal Jwt jwt) {
    return reindex.start(org(jwt));
  }

  /**
   * Reads rebuild progress.
   *
   * @param jwt authenticated admin
   * @return current progress
   */
  @GetMapping
  public KnowledgeReindexService.ReindexProgress status(@AuthenticationPrincipal Jwt jwt) {
    return reindex.progress(org(jwt));
  }

  private static String org(Jwt jwt) {
    String orgId = jwt.getClaimAsString("org_id");
    if (orgId == null || orgId.isBlank()) throw new IllegalStateException("缺少组织身份");
    return orgId;
  }
}
