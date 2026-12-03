package com.deepersonal.deepersonal.server.knowledge.application;

import com.deepersonal.deepersonal.server.model.application.SecretCipher;
import com.deepersonal.deepersonal.server.model.infrastructure.ProviderMapper;
import com.deepersonal.deepersonal.server.model.infrastructure.ProviderRow;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Calls the configured Qwen embedding endpoint for one organization. */
@Service
public class KnowledgeEmbeddingClient {

  private final ProviderMapper providers;
  private final SecretCipher secretCipher;
  private final ObjectMapper objectMapper;
  private final RagSettingsService settings;
  private final HttpClient client = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(10))
      .build();

  /**
   * Creates the embedding client.
   *
   * @param providers provider mapper
   * @param secretCipher provider-secret cipher
   * @param objectMapper JSON mapper
   * @param settings RAG settings
   */
  public KnowledgeEmbeddingClient(
      ProviderMapper providers,
      SecretCipher secretCipher,
      ObjectMapper objectMapper,
      RagSettingsService settings) {
    this.providers = providers;
    this.secretCipher = secretCipher;
    this.objectMapper = objectMapper;
    this.settings = settings;
  }

  /** @param orgId organization id @return configured embedding model id. */
  public String model(String orgId) {
    return settings.embedding(orgId).model();
  }

  /** @param orgId organization id @return configured vector dimensions. */
  public int dimensions(String orgId) {
    return settings.embedding(orgId).dimensions();
  }

  /**
   * Embeds a batch of texts.
   *
   * @param orgId organization id
   * @param texts input texts
   * @return vectors in input order, empty when no Qwen provider is configured
   */
  public EmbeddingResult embed(String orgId, List<String> texts) {
    RagSettingsService.EmbeddingConfig config = settings.embedding(orgId);
    if (!config.enabled() || texts.isEmpty()) return new EmbeddingResult(config.model(), List.of());
    ProviderRow provider = providers.findByOrg(orgId).stream()
        .filter(ProviderRow::isEnabled)
        .filter(row -> "QWEN".equals(row.getKind()))
        .findFirst()
        .orElse(null);
    if (provider == null || provider.getApiKeyCiphertext() == null) {
      return new EmbeddingResult(config.model(), List.of());
    }
    try {
      var payload = objectMapper.createObjectNode();
      payload.put("model", config.model());
      payload.put("dimensions", config.dimensions());
      var input = payload.putArray("input");
      texts.forEach(input::add);
      HttpRequest request = HttpRequest.newBuilder(
              URI.create(provider.getBaseUrl().replaceAll("/+$", "") + "/embeddings"))
          .timeout(Duration.ofSeconds(120))
          .header("Authorization", "Bearer " + secretCipher.decrypt(provider.getApiKeyCiphertext()))
          .header("Content-Type", "application/json")
          .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
          .build();
      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() >= 400) {
        throw new IllegalStateException("Embedding 服务返回 HTTP " + response.statusCode());
      }
      JsonNode data = objectMapper.readTree(response.body()).path("data");
      List<double[]> vectors = new ArrayList<>();
      for (JsonNode item : data) {
        JsonNode embedding = item.path("embedding");
        double[] vector = new double[embedding.size()];
        for (int index = 0; index < embedding.size(); index++) vector[index] = embedding.get(index).asDouble();
        vectors.add(vector);
      }
      if (vectors.size() != texts.size()) {
        throw new IllegalStateException("Embedding 返回数量不匹配");
      }
      return new EmbeddingResult(config.model(), vectors);
    } catch (Exception error) {
      throw new IllegalStateException(error.getMessage() == null ? "Embedding 调用失败" : error.getMessage(), error);
    }
  }
}
