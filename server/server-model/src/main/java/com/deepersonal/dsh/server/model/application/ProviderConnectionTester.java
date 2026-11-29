package com.deepersonal.deepersonal.server.model.application;

import com.deepersonal.deepersonal.server.model.domain.ConnectionTestResult;
import com.deepersonal.deepersonal.server.model.infrastructure.ProviderRow;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.stereotype.Service;

/** Performs a bounded provider connectivity check. */
@Service
public class ProviderConnectionTester {

  private final HttpClient client = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(5))
      .build();

  /**
   * Tests one provider by listing its models.
   *
   * @param provider provider row with an encrypted secret
   * @param apiKey decrypted API key
   * @return connectivity result
   */
  public ConnectionTestResult test(ProviderRow provider, String apiKey) {
    long started = System.nanoTime();
    if ("AZURE_OPENAI".equals(provider.getKind())) {
      return new ConnectionTestResult(
          false, "Azure OpenAI 连接测试暂未支持，请通过模型调用验证", elapsed(started));
    }
    try {
      HttpRequest.Builder request = HttpRequest.newBuilder()
          .uri(URI.create(modelsUri(provider)))
          .timeout(Duration.ofSeconds(8))
          .GET();
      if ("ANTHROPIC".equals(provider.getKind())) {
        request.header("x-api-key", apiKey);
        request.header("anthropic-version", "2023-06-01");
      } else {
        request.header("Authorization", "Bearer " + apiKey);
      }
      HttpResponse<Void> response = client.send(request.build(), HttpResponse.BodyHandlers.discarding());
      long latency = elapsed(started);
      if (response.statusCode() >= 200 && response.statusCode() < 300) {
        return new ConnectionTestResult(true, "连接成功（HTTP " + response.statusCode() + "）", latency);
      }
      return new ConnectionTestResult(
          false, "上游返回 HTTP " + response.statusCode(), latency);
    } catch (InterruptedException error) {
      Thread.currentThread().interrupt();
      return new ConnectionTestResult(false, "连接被中断", elapsed(started));
    } catch (Exception error) {
      String message = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
      return new ConnectionTestResult(false, "连接失败：" + message, elapsed(started));
    }
  }

  private static String modelsUri(ProviderRow provider) {
    String base = provider.getBaseUrl().replaceAll("/+$", "");
    if ("ANTHROPIC".equals(provider.getKind())) {
      return base + "/v1/models";
    }
    return base + "/models";
  }

  private static long elapsed(long started) {
    return (System.nanoTime() - started) / 1_000_000;
  }
}
