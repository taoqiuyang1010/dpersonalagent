package com.deepersonal.deepersonal.server.model.application;

import com.deepersonal.deepersonal.server.model.domain.AccessRuleSummary;
import com.deepersonal.deepersonal.server.model.infrastructure.AccessRuleRow;
import com.deepersonal.deepersonal.server.model.infrastructure.ModelAccessRuleMapper;
import com.deepersonal.deepersonal.server.model.infrastructure.ModelMapper;
import com.deepersonal.deepersonal.server.model.infrastructure.ModelRow;
import com.deepersonal.deepersonal.server.model.infrastructure.ProviderMapper;
import com.deepersonal.deepersonal.server.model.infrastructure.ProviderRow;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Model access-rule use cases and client filtering. */
@Service
public class ModelAccessService {

  private static final Set<String> SUBJECT_TYPES = Set.of("USER", "ROLE");

  private final ModelAccessRuleMapper rules;
  private final ModelMapper models;
  private final ProviderMapper providers;

  /**
   * Creates the service.
   *
   * @param rules access-rule mapper
   * @param models model mapper
   * @param providers provider mapper
   */
  public ModelAccessService(
      ModelAccessRuleMapper rules,
      ModelMapper models,
      ProviderMapper providers) {
    this.rules = rules;
    this.models = models;
    this.providers = providers;
  }

  /**
   * Lists rules for one organization.
   *
   * @param orgId organization id
   * @param modelId optional model id
   * @return rules ordered newest first
   */
  public List<AccessRuleSummary> listRules(String orgId, String modelId) {
    return rules.findByOrg(orgId, modelId).stream()
        .map(ModelAccessService::toSummary)
        .toList();
  }

  /**
   * Creates one access rule.
   *
   * @param orgId organization id
   * @param modelId model id
   * @param subjectType {@code USER} or {@code ROLE}
   * @param subjectId user or role id
   * @param tokenQuota optional token quota
   * @return the created rule
   */
  @Transactional
  public AccessRuleSummary createRule(
      String orgId,
      String modelId,
      String subjectType,
      String subjectId,
      Long tokenQuota) {
    String normalizedType = subjectType.trim().toUpperCase(Locale.ROOT);
    if (!SUBJECT_TYPES.contains(normalizedType)) {
      throw new InvalidAccessRuleException("subjectType must be USER or ROLE");
    }
    if (tokenQuota != null && tokenQuota < 0) {
      throw new InvalidAccessRuleException("tokenQuota must not be negative");
    }
    ModelRow model = models.findById(modelId);
    if (model == null) {
      throw new ModelNotFoundException("Model not found");
    }
    ProviderRow provider = providers.findById(model.getProviderId());
    if (provider == null || !provider.getOrgId().equals(orgId)) {
      throw new ModelNotFoundException("Model not found");
    }
    AccessRuleRow row = new AccessRuleRow();
    row.setId(UUID.randomUUID().toString());
    row.setOrgId(orgId);
    row.setModelId(modelId);
    row.setSubjectType(normalizedType);
    row.setSubjectId(subjectId.trim());
    row.setTokenQuota(tokenQuota);
    row.setEnabled(true);
    row.setCreatedAt(Instant.now());
    rules.insert(row);
    return toSummary(row);
  }

  /**
   * Deletes one access rule.
   *
   * @param orgId organization id
   * @param id rule id
   */
  @Transactional
  public void deleteRule(String orgId, String id) {
    if (rules.delete(id, orgId) == 0) {
      throw new ModelNotFoundException("Access rule not found");
    }
  }

  /**
   * Resolves the model ids a user may call.
   *
   * <p>A model is available only through an enabled rule that names the user or one of
   * their roles; configuring a model grants nobody access. An organization with no
   * matching rule therefore yields an empty set.</p>
   *
   * @param orgId organization id
   * @param userId user id
   * @param roles role codes
   * @return allowed model ids, empty when no rule grants one
   */
  public Set<String> allowedModelIds(String orgId, String userId, List<String> roles) {
    Set<String> allowed = new LinkedHashSet<>();
    for (AccessRuleRow rule : rules.findEnabledByOrg(orgId)) {
      if (matches(rule, userId, roles)) {
        allowed.add(rule.getModelId());
      }
    }
    return allowed;
  }

  /**
   * Resolves the most restrictive token quota for one user and model.
   *
   * @param orgId organization id
   * @param userId user id
   * @param roles role codes
   * @param modelId model id
   * @return the smallest matching quota, or null when no quota applies
   */
  public Long effectiveQuota(String orgId, String userId, List<String> roles, String modelId) {
    Long quota = null;
    for (AccessRuleRow rule : rules.findEnabledByOrg(orgId)) {
      if (!rule.getModelId().equals(modelId)
          || rule.getTokenQuota() == null
          || !matches(rule, userId, roles)) {
        continue;
      }
      quota = quota == null ? rule.getTokenQuota() : Math.min(quota, rule.getTokenQuota());
    }
    return quota;
  }

  private static boolean matches(AccessRuleRow rule, String userId, List<String> roles) {
    boolean userMatch = "USER".equals(rule.getSubjectType())
        && rule.getSubjectId().equals(userId);
    boolean roleMatch = "ROLE".equals(rule.getSubjectType())
        && roles != null
        && roles.contains(rule.getSubjectId());
    return userMatch || roleMatch;
  }

  private static AccessRuleSummary toSummary(AccessRuleRow row) {
    return new AccessRuleSummary(
        row.getId(),
        row.getOrgId(),
        row.getModelId(),
        row.getSubjectType(),
        row.getSubjectId(),
        row.getTokenQuota(),
        row.isEnabled(),
        row.getCreatedAt());
  }
}
