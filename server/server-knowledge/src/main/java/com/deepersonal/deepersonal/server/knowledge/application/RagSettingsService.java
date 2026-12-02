package com.deepersonal.deepersonal.server.knowledge.application;

import com.deepersonal.deepersonal.server.knowledge.infrastructure.SystemSettingMapper;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Resolves the organization's global RAG settings. */
@Service
public class RagSettingsService {

  private static final String THRESHOLD_KEY = "knowledge.rag.threshold";
  private final SystemSettingMapper settings;
  private final double fallbackThreshold;

  /**
   * Creates the settings service.
   *
   * @param settings setting mapper
   * @param fallbackThreshold deployment default
   */
  public RagSettingsService(
      SystemSettingMapper settings,
      @Value("${knowledge.rag.threshold:0.65}") double fallbackThreshold) {
    this.settings = settings;
    this.fallbackThreshold = fallbackThreshold;
  }

  /**
   * Reads the effective threshold.
   *
   * @param orgId organization id
   * @return threshold in the range 0..1
   */
  public double threshold(String orgId) {
    try {
      String value = settings.find(orgId, THRESHOLD_KEY);
      if (value == null) return fallbackThreshold;
      double parsed = Double.parseDouble(value);
      return parsed >= 0 && parsed <= 1 ? parsed : fallbackThreshold;
    } catch (Exception ignored) {
      return fallbackThreshold;
    }
  }

  /**
   * Persists the threshold.
   *
   * @param orgId organization id
   * @param threshold threshold in the range 0..1
   */
  public void setThreshold(String orgId, double threshold) {
    if (threshold < 0 || threshold > 1) throw new IllegalArgumentException("阈值必须在 0 到 1 之间");
    settings.put(orgId, THRESHOLD_KEY, Double.toString(threshold), Instant.now());
  }
}
