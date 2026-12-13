package com.deepersonal.deepersonal.server.model.api;

import com.deepersonal.deepersonal.server.model.application.ModelAdminService;
import com.deepersonal.deepersonal.server.model.domain.AccessRuleSummary;
import com.deepersonal.deepersonal.server.model.domain.ConnectionTestResult;
import com.deepersonal.deepersonal.server.model.domain.ModelSummary;
import com.deepersonal.deepersonal.server.model.domain.OrgModelSummary;
import com.deepersonal.deepersonal.server.model.domain.ProviderSummary;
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

/** Admin model management endpoints. */
@RestController
@RequestMapping("/api/admin/v1")
public class AdminModelController {

  private final ModelAdminService modelAdminService;
  private final com.deepersonal.deepersonal.server.model.application.ModelAccessService accessService;

  /**
   * Creates the controller.
   *
   * @param modelAdminService model service
   * @param accessService access-rule service
   */
  public AdminModelController(
      ModelAdminService modelAdminService,
      com.deepersonal.deepersonal.server.model.application.ModelAccessService accessService) {
    this.modelAdminService = modelAdminService;
    this.accessService = accessService;
  }

  /**
   * Lists providers in the administrator's organization.
   *
   * @param jwt administrator token
   * @return providers without secret material
   */
  @GetMapping("/providers")
  public List<ProviderSummary> providers(@AuthenticationPrincipal Jwt jwt) {
    return modelAdminService.listProviders(jwt.getClaimAsString("org_id"));
  }

  /**
   * Creates a provider.
   *
   * @param request create payload
   * @param jwt administrator token
   * @return the created provider
   */
  @PostMapping("/providers")
  @ResponseStatus(HttpStatus.CREATED)
  public ProviderSummary createProvider(
      @Valid @RequestBody CreateProviderRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return modelAdminService.createProvider(
        jwt.getClaimAsString("org_id"),
        request.name(),
        request.kind(),
        request.baseUrl(),
        request.apiKey(),
        request.enabled());
  }

  /**
   * Enables or disables a provider.
   *
   * @param id provider id
   * @param request status payload
   * @param jwt administrator token
   * @return the updated provider
   */
  @PatchMapping("/providers/{id}/status")
  public ProviderSummary updateProviderStatus(
      @PathVariable String id,
      @RequestBody StatusRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return modelAdminService.setProviderEnabled(
        jwt.getClaimAsString("org_id"), id, request.enabled());
  }

  /**
   * Updates a provider and optionally rotates its API key.
   *
   * @param id provider id
   * @param request update payload
   * @param jwt administrator token
   * @return the updated provider
   */
  @PutMapping("/providers/{id}")
  public ProviderSummary updateProvider(
      @PathVariable String id,
      @Valid @RequestBody UpdateProviderRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return modelAdminService.updateProvider(
        jwt.getClaimAsString("org_id"),
        id,
        request.name(),
        request.kind(),
        request.baseUrl(),
        request.apiKey(),
        request.enabled());
  }

  /**
   * Tests a provider with its stored key.
   *
   * @param id provider id
   * @param jwt administrator token
   * @return connectivity result
   */
  @PostMapping("/providers/{id}/test")
  public ConnectionTestResult testProvider(
      @PathVariable String id,
      @AuthenticationPrincipal Jwt jwt) {
    return modelAdminService.testProvider(jwt.getClaimAsString("org_id"), id);
  }

  /**
   * Lists models for one provider.
   *
   * @param id provider id
   * @param jwt administrator token
   * @return models ordered by display name
   */
  @GetMapping("/providers/{id}/models")
  public List<ModelSummary> models(
      @PathVariable String id,
      @AuthenticationPrincipal Jwt jwt) {
    return modelAdminService.listModels(jwt.getClaimAsString("org_id"), id);
  }

  /**
   * Creates one model under a provider.
   *
   * @param id provider id
   * @param request create payload
   * @param jwt administrator token
   * @return the created model
   */
  @PostMapping("/providers/{id}/models")
  @ResponseStatus(HttpStatus.CREATED)
  public ModelSummary createModel(
      @PathVariable String id,
      @Valid @RequestBody CreateModelRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return modelAdminService.createModel(
        jwt.getClaimAsString("org_id"),
        id,
        request.upstreamName(),
        request.displayName(),
        request.contextWindow(),
        request.maxOutputTokens(),
        request.capabilities());
  }

  /**
   * Updates one model.
   *
   * @param id model id
   * @param request update payload
   * @param jwt administrator token
   * @return the updated model
   */
  @PutMapping("/models/{id}")
  public ModelSummary updateModel(
      @PathVariable String id,
      @Valid @RequestBody CreateModelRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return modelAdminService.updateModel(
        jwt.getClaimAsString("org_id"),
        id,
        request.upstreamName(),
        request.displayName(),
        request.contextWindow(),
        request.maxOutputTokens(),
        request.capabilities());
  }

  /**
   * Deletes one model.
   *
   * @param id model id
   * @param jwt administrator token
   */
  @DeleteMapping("/models/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteModel(
      @PathVariable String id,
      @AuthenticationPrincipal Jwt jwt) {
    modelAdminService.deleteModel(jwt.getClaimAsString("org_id"), id);
  }

  /**
   * Enables or disables a model.
   *
   * @param id model id
   * @param request status payload
   * @param jwt administrator token
   * @return the updated model
   */
  @PatchMapping("/models/{id}/status")
  public ModelSummary updateModelStatus(
      @PathVariable String id,
      @RequestBody StatusRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return modelAdminService.setModelEnabled(
        jwt.getClaimAsString("org_id"), id, request.enabled());
  }

  /**
   * Lists every catalog model in the administrator's organization.
   *
   * <p>Access-rule editing needs one list across providers, including disabled
   * models, so an administrator can grant a model before enabling it.</p>
   *
   * @param jwt administrator token
   * @return models ordered by provider then display name
   */
  @GetMapping("/models")
  public List<OrgModelSummary> orgModels(@AuthenticationPrincipal Jwt jwt) {
    return modelAdminService.listOrgModels(jwt.getClaimAsString("org_id"));
  }

  /**
   * Lists access rules in the administrator's organization.
   *
   * @param modelId optional model id
   * @param jwt administrator token
   * @return rules ordered newest first
   */
  @GetMapping("/access-rules")
  public List<AccessRuleSummary> accessRules(
      @RequestParam(required = false) String modelId,
      @AuthenticationPrincipal Jwt jwt) {
    return accessService.listRules(jwt.getClaimAsString("org_id"), modelId);
  }

  /**
   * Creates one access rule.
   *
   * @param request create payload
   * @param jwt administrator token
   * @return the created rule
   */
  @PostMapping("/access-rules")
  @ResponseStatus(HttpStatus.CREATED)
  public AccessRuleSummary createAccessRule(
      @Valid @RequestBody CreateAccessRuleRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return accessService.createRule(
        jwt.getClaimAsString("org_id"),
        request.modelId(),
        request.subjectType(),
        request.subjectId(),
        request.tokenQuota());
  }

  /**
   * Deletes one access rule.
   *
   * @param id rule id
   * @param jwt administrator token
   */
  @DeleteMapping("/access-rules/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteAccessRule(
      @PathVariable String id,
      @AuthenticationPrincipal Jwt jwt) {
    accessService.deleteRule(jwt.getClaimAsString("org_id"), id);
  }
}
