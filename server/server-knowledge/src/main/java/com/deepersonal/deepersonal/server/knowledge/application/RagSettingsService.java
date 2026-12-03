package com.deepersonal.deepersonal.server.knowledge.application;

import com.deepersonal.deepersonal.server.knowledge.infrastructure.SystemSettingMapper;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Resolves the organization's global RAG settings. */
@Service
public class RagSettingsService {

  private static final String THRESHOLD_KEY = "knowledge.rag.threshold";
  private static final String EMBEDDING_MODEL_KEY = "knowledge.embedding.model";
  private static final String EMBEDDING_DIMENSIONS_KEY = "knowledge.embedding.dimensions";
  private static final String EMBEDDING_ENABLED_KEY = "knowledge.embedding.enabled";

  private final SystemSettingMapper settings;
  private final double fallbackThreshold;
  private final String fallbackEmbeddingModel;
  private final int fallbackEmbeddingDimensions;

  /**
   * Creates the settings service.
   *
   * @param settings setting mapper
   * @param fallbackThreshold deployment default
   * @param fallbackEmbeddingModel deployment default
   * @param fallbackEmbeddingDimensions deployment default
   */
  public RagSettingsService(
      SystemSettingMapper settings,
      @Value("${knowledge.rag.threshold:0.65}") double fallbackThreshold,
      @Value("${knowledge.embedding.model:text-embedding-v4}") String fallbackEmbeddingModel,
      @Value("${knowledge.embedding.dimensions:1024}") int fallbackEmbeddingDimensions) {
    this.settings = settings;
    this.fallbackThreshold = fallbackThreshold;
    this.fallbackEmbeddingModel = fallbackEmbeddingModel;
    this.fallbackEmbeddingDimensions = fallbackEmbeddingDimensions;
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

  /**
   * Reads the effective embedding configuration.
   *
   * @param orgId organization id
   * @return embedding configuration
   */
  public EmbeddingConfig embedding(String orgId) {
    String model = value(orgId, EMBEDDING_MODEL_KEY, fallbackEmbeddingModel);
    int dimensions = fallbackEmbeddingDimensions;
    try {
      String stored = settings.find(orgId, EMBEDDING_DIMENSIONS_KEY);
      if (stored != null) dimensions = Integer.parseInt(stored);
    } catch (Exception ignored) {
      // Keep the deployment default.
    }
    boolean enabled = !"false".equalsIgnoreCase(value(orgId, EMBEDDING_ENABLED_KEY, "true"));
    return new EmbeddingConfig(model, dimensions, enabled);
  }

  /**
   * Persists embedding configuration.
   *
   * @param orgId organization id
   * @param model model id
   * @param dimensions vector dimensions
   * @param enabled whether embedding is enabled
   */
  public void setEmbedding(String orgId, String model, int dimensions, boolean enabled) {
    String normalized = model == null ? "" : model.trim();
    if (normalized.isEmpty()) throw new IllegalArgumentException("Embedding 模型不能为空");
    if (dimensions < 1 || dimensions > 8192) throw new IllegalArgumentException("向量维度必须在 1 到 8192 之间");
    Instant now = Instant.now();
    settings.put(orgId, EMBEDDING_MODEL_KEY, normalized, now);
    settings.put(orgId, EMBEDDING_DIMENSIONS_KEY, Integer.toString(dimensions), now);
    settings.put(orgId, EMBEDDING_ENABLED_KEY, Boolean.toString(enabled), now);
  }

  private String value(String orgId, String key, String fallback) {
    try {
      String stored = settings.find(orgId, key);
      return stored == null || stored.isBlank() ? fallback : stored;
    } catch (Exception ignored) {
      return fallback;
    }
  }

  /**
   * Effective embedding configuration.
   *
   * @param model model id
   * @param dimensions vector dimensions
   * @param enabled whether embedding calls are enabled
   */
  public record EmbeddingConfig(String model, int dimensions, boolean enabled) {
  }
}
