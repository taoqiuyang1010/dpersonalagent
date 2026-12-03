package com.deepersonal.deepersonal.server.model.application;

import com.deepersonal.deepersonal.server.model.domain.TokenUsage;
import com.deepersonal.deepersonal.server.model.domain.UsageSummary;
import com.deepersonal.deepersonal.server.model.infrastructure.ModelUsageMapper;
import com.deepersonal.deepersonal.server.model.infrastructure.UsageRow;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads and accumulates model token usage. */
@Service
public class ModelUsageService {

  private final ModelUsageMapper usage;

  /**
   * Creates the service.
   *
   * @param usage usage mapper
   */
  public ModelUsageService(ModelUsageMapper usage) {
    this.usage = usage;
  }

  /**
   * Reads total tokens for one user and model.
   *
   * @param orgId organization id
   * @param userId user id
   * @param modelId model id
   * @return total tokens; zero when no usage exists
   */
  public long totalTokens(String orgId, String userId, String modelId) {
    Long total = usage.findTotalTokens(orgId, userId, modelId);
    return total == null ? 0 : total;
  }

  /**
   * Accumulates one completion's usage.
   *
   * @param orgId organization id
   * @param userId user id
   * @param modelId model id
   * @param tokenUsage upstream usage, or null when the provider omitted it
   */
  @Transactional
  public void record(String orgId, String userId, String modelId, TokenUsage tokenUsage) {
    long prompt = tokenUsage == null ? 0 : Math.max(tokenUsage.promptTokens(), 0);
    long completion = tokenUsage == null ? 0 : Math.max(tokenUsage.completionTokens(), 0);
    long total = tokenUsage == null ? 0 : Math.max(tokenUsage.totalTokens(), 0);
    usage.add(orgId, userId, modelId, prompt, completion, total);
  }

  /**
   * Lists usage rows for the admin monitoring view.
   *
   * @param orgId organization id
   * @param query optional user login or display-name search
   * @param modelId optional model id
   * @param limit row limit, clamped to 1..500
   * @param from inclusive start date, or null
   * @param to exclusive end date, or null
   * @return usage rows ordered by total tokens
   */
  public List<UsageSummary> listUsage(
      String orgId, String query, String modelId, int limit, java.time.LocalDate from, java.time.LocalDate to) {
    int safeLimit = Math.min(Math.max(limit, 1), 500);
    String normalizedQuery = query == null || query.isBlank() ? null : query.trim();
    String normalizedModel = modelId == null || modelId.isBlank() ? null : modelId.trim();
    java.time.Instant fromInstant = from == null ? null : from.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant();
    java.time.Instant toInstant = to == null ? null : to.plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant();
    return usage.findUsage(orgId, normalizedQuery, normalizedModel, fromInstant, toInstant, safeLimit).stream()
        .map(ModelUsageService::toSummary)
        .toList();
  }

  private static UsageSummary toSummary(UsageRow row) {
    return new UsageSummary(
        row.getUserId(),
        row.getLogin(),
        row.getDisplayName(),
        row.getModelId(),
        row.getModelDisplayName(),
        row.getPromptTokens(),
        row.getCompletionTokens(),
        row.getTotalTokens(),
        row.getRequestCount(),
        row.getUpdatedAt());
  }
}
