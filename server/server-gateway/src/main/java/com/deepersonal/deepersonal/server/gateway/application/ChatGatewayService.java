package com.deepersonal.deepersonal.server.gateway.application;

import com.deepersonal.deepersonal.server.gateway.api.GatewayException;
import com.deepersonal.deepersonal.server.knowledge.application.KnowledgeSearchService;
import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeSearchHit;
import com.deepersonal.deepersonal.server.model.analytics.WorkbenchService;
import com.deepersonal.deepersonal.server.model.application.ModelAccessService;
import com.deepersonal.deepersonal.server.model.application.ModelUsageService;
import com.deepersonal.deepersonal.server.model.application.SecretCipher;
import com.deepersonal.deepersonal.server.model.domain.TokenUsage;
import com.deepersonal.deepersonal.server.model.infrastructure.ModelMapper;
import com.deepersonal.deepersonal.server.model.infrastructure.ModelRow;
import com.deepersonal.deepersonal.server.model.infrastructure.ProviderMapper;
import com.deepersonal.deepersonal.server.model.infrastructure.ProviderRow;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/** Streams OpenAI-compatible chat completions through an enabled provider. */
@Service
public class ChatGatewayService {

  private static final Logger LOG = LoggerFactory.getLogger(ChatGatewayService.class);
  private static final Set<String> STREAMING_KINDS = Set.of(
      "DEEPSEEK",
      "OPENAI",
      "GLM",
      "QWEN",
      "OPENAI_COMPATIBLE");
  /** Marker the Client appends to a prompt that must answer without knowledge retrieval. */
  private static final String KNOWLEDGE_OFF_MARKER = "KNOWLEDGE_OFF";
  /** Request header value that disables knowledge retrieval for one call. */
  private static final String RETRIEVAL_OFF = "off";
  /** Lead of an answer produced with knowledge retrieval disabled. */
  private static final String RETRIEVAL_OFF_PREFIX = "> 【来源：大模型（知识库检索已关闭）】\n\n";

  private final ModelMapper models;
  private final ProviderMapper providers;
  private final ModelAccessService accessService;
  private final ModelUsageService usageService;
  private final SecretCipher secretCipher;
  private final KnowledgeSearchService knowledgeSearch;
  private final WorkbenchService workbench;
  private final ObjectMapper objectMapper;
  private final HttpClient client = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(10))
      .build();
  private final ExecutorService executor = Executors.newFixedThreadPool(16, runnable -> {
    Thread thread = new Thread(runnable, "chat-gateway");
    thread.setDaemon(true);
    return thread;
  });

  /**
   * Creates the service.
   *
   * @param models model mapper
   * @param providers provider mapper
   * @param accessService access-rule service
   * @param usageService usage service
   * @param secretCipher provider-secret cipher
   * @param knowledgeSearch knowledge retrieval
   * @param workbench workbench question recording
   * @param objectMapper JSON mapper
   */
  public ChatGatewayService(
      ModelMapper models,
      ProviderMapper providers,
      ModelAccessService accessService,
      ModelUsageService usageService,
      SecretCipher secretCipher,
      KnowledgeSearchService knowledgeSearch,
      WorkbenchService workbench,
      ObjectMapper objectMapper) {
    this.models = models;
    this.providers = providers;
    this.accessService = accessService;
    this.usageService = usageService;
    this.secretCipher = secretCipher;
    this.knowledgeSearch = knowledgeSearch;
    this.workbench = workbench;
    this.objectMapper = objectMapper;
  }

  /**
   * Validates a request and starts an SSE stream.
   *
   * @param body OpenAI-compatible request body
   * @param knowledgeRetrieval optional {@code X-Knowledge-Retrieval} header; {@code off} answers without retrieval
   * @param jwt authenticated client token
   * @return SSE emitter
   */
  public SseEmitter stream(JsonNode body, String knowledgeRetrieval, Jwt jwt) {
    if (body == null || !body.isObject()) {
      throw new GatewayException(HttpStatus.BAD_REQUEST, "chat_body_invalid", "Request body must be an object");
    }
    String modelId = body.path("model").asString("");
    if (modelId.isBlank()) {
      throw new GatewayException(HttpStatus.BAD_REQUEST, "chat_model_missing", "model is required");
    }
    if (!body.path("stream").asBoolean(false)) {
      throw new GatewayException(
          HttpStatus.BAD_REQUEST, "chat_stream_required", "stream=true is required");
    }
    JsonNode messages = body.path("messages");
    if (!messages.isArray() || messages.isEmpty()) {
      throw new GatewayException(
          HttpStatus.BAD_REQUEST, "chat_messages_missing", "messages must be a non-empty array");
    }

    String orgId = jwt.getClaimAsString("org_id");
    String userId = jwt.getSubject();
    java.util.List<String> roles = jwt.getClaimAsStringList("roles");
    ModelRow model = models.findById(modelId);
    if (model == null || !model.isEnabled()) {
      throw new GatewayException(HttpStatus.NOT_FOUND, "chat_model_not_found", "Model not found");
    }
    ProviderRow provider = providers.findById(model.getProviderId());
    if (provider == null || !provider.isEnabled() || !provider.getOrgId().equals(orgId)) {
      throw new GatewayException(HttpStatus.NOT_FOUND, "chat_provider_not_found", "Provider not found");
    }
    Set<String> allowed = accessService.allowedModelIds(orgId, userId, roles);
    if (!allowed.contains(modelId)) {
      throw new GatewayException(HttpStatus.FORBIDDEN, "chat_model_forbidden", "Model is not allowed");
    }
    Long quota = accessService.effectiveQuota(orgId, userId, roles, modelId);
    if (quota != null && usageService.totalTokens(orgId, userId, modelId) >= quota) {
      throw new GatewayException(
          HttpStatus.TOO_MANY_REQUESTS, "chat_quota_exceeded", "Token quota exceeded");
    }
    if (!STREAMING_KINDS.contains(provider.getKind())) {
      throw new GatewayException(
          HttpStatus.NOT_IMPLEMENTED,
          "chat_provider_unsupported",
          "Provider kind is not supported by the streaming gateway yet");
    }
    if (provider.getApiKeyCiphertext() == null || provider.getApiKeyCiphertext().isBlank()) {
      throw new GatewayException(
          HttpStatus.INTERNAL_SERVER_ERROR, "chat_provider_key_missing", "Provider key is missing");
    }

    String apiKey = secretCipher.decrypt(provider.getApiKeyCiphertext());
    ObjectNode upstream = ((ObjectNode) body).deepCopy();
    // The switch is addressed to this gateway; the upstream provider rejects unknown fields.
    upstream.remove("knowledgeEnabled");
    upstream.put("model", model.getUpstreamName());
    upstream.put("stream", true);
    ObjectNode streamOptions = upstream.get("stream_options") instanceof ObjectNode existing
        ? existing
        : upstream.putObject("stream_options");
    streamOptions.put("include_usage", true);
    boolean knowledgeOff = retrievalDisabled(body, knowledgeRetrieval);
    stripGatewayNotices(upstream.path("messages"));
    if (knowledgeOff) {
      stripKnowledgeMarker(upstream.path("messages"));
      augmentKnowledgeOff(upstream);
    }
    String query = lastUserText(upstream.path("messages"));
    boolean supplement = isSupplementRequest(query);
    List<KnowledgeSearchHit> hits = supplement || knowledgeOff ? List.of() : retrieve(query, orgId, userId);
    if (hits.stream().anyMatch(KnowledgeSearchHit::baseAccessible)) {
      augmentMessages(upstream, hits);
    } else if (supplement) {
      augmentSupplement(upstream);
    }
    String sourcePrefix = supplement
        ? "> 【AI补充内容，非内部规范】\n\n"
        : knowledgeOff ? RETRIEVAL_OFF_PREFIX : sourcePrefix(hits);
    boolean knowledgeHit = hits.stream().anyMatch(KnowledgeSearchHit::baseAccessible);
    String answerSource = supplement ? "SUPPLEMENT" : knowledgeOff ? "MODEL_DISABLED" : knowledgeHit ? "KNOWLEDGE" : "MODEL";
    try {
      workbench.recordQuestion(orgId, userId, query, knowledgeHit, answerSource);
    } catch (Exception error) {
      LOG.warn("Unable to record workbench question for {}: {}", userId, error.getMessage());
    }
    String payload = objectMapper.writeValueAsString(upstream);
    URI uri = URI.create(provider.getBaseUrl().replaceAll("/+$", "") + "/chat/completions");

    SseEmitter emitter = new SseEmitter(Duration.ofMinutes(5).toMillis());
    AtomicBoolean closed = new AtomicBoolean(false);
    AtomicReference<Future<?>> task = new AtomicReference<>();
    emitter.onCompletion(() -> {
      closed.set(true);
      cancel(task);
    });
    emitter.onTimeout(() -> {
      closed.set(true);
      cancel(task);
      emitter.complete();
    });
    emitter.onError(error -> {
      closed.set(true);
      cancel(task);
    });

    Future<?> future = executor.submit(
        () -> forward(emitter, closed, uri, apiKey, payload, orgId, userId, modelId, sourcePrefix,
            model.getUpstreamName(), hits.stream().anyMatch(KnowledgeSearchHit::baseAccessible)));
    task.set(future);
    return emitter;
  }

  private List<KnowledgeSearchHit> retrieve(String query, String orgId, String userId) {
    if (query == null || query.isBlank()) return List.of();
    try {
      return knowledgeSearch.search(orgId, userId, query, 5);
    } catch (Exception error) {
      LOG.warn("Knowledge retrieval failed for {}: {}", userId, error.getMessage());
      return List.of();
    }
  }

  private static String lastUserText(JsonNode messages) {
    if (!messages.isArray()) return "";
    for (int index = messages.size() - 1; index >= 0; index--) {
      JsonNode message = messages.get(index);
      if (!"user".equals(message.path("role").asString(""))) continue;
      JsonNode content = message.path("content");
      if (content.isString()) return content.asString();
      if (content.isArray()) {
        StringBuilder text = new StringBuilder();
        for (JsonNode part : content) {
          if (part.path("type").asString("").equals("text")) {
            String value = part.path("text").asString("");
            if (!value.isEmpty()) text.append(value).append('\n');
          }
        }
        return text.toString().trim();
      }
    }
    return "";
  }

  /**
   * Whether this call must answer without knowledge retrieval.
   *
   * <p>The Client states the per-Session switch in the {@code X-Knowledge-Retrieval}
   * header, as a {@code knowledgeEnabled: false} body field, or as the composer's
   * inline marker. Any of them disables retrieval for the whole call.</p>
   */
  private static boolean retrievalDisabled(JsonNode body, String knowledgeRetrieval) {
    if (knowledgeRetrieval != null && RETRIEVAL_OFF.equalsIgnoreCase(knowledgeRetrieval.trim())) {
      return true;
    }
    JsonNode enabled = body.get("knowledgeEnabled");
    if (enabled != null && !enabled.asBoolean(true)) {
      return true;
    }
    return lastUserText(body.path("messages")).contains(KNOWLEDGE_OFF_MARKER);
  }

  private static void stripKnowledgeMarker(JsonNode messages) {
    if (!messages.isArray()) return;
    for (JsonNode message : messages) {
      if (!(message instanceof ObjectNode object)) continue;
      JsonNode content = object.get("content");
      if (content != null && content.isString()) {
        object.put("content", content.asString()
            .replace("\u200B[" + KNOWLEDGE_OFF_MARKER + "]\u200B", "")
            .replace(KNOWLEDGE_OFF_MARKER, ""));
      }
    }
  }

  private static boolean isSupplementRequest(String query) {
    return query != null && (query.contains("AI补充") || query.contains("补充拓展说明") || query.contains("补充说明"));
  }

  private void augmentSupplement(ObjectNode upstream) {
    String instructions = """
        你是 AI 补充说明助手。用户刚刚收到知识库答案，点击了“让AI补充拓展说明”。
        你的任务是基于上一条知识库答案做通俗解释、延伸思路和参考建议。
        不得声称公司制度、内部规范或标准要求；不得编造内部人员、联系方式或文档。
        所有内容都是 AI 补充，不是内部规范。
        如果涉及推测，使用“可能”“通常”“建议确认”等措辞。
        """;
    JsonNode original = upstream.get("messages");
    var messages = objectMapper.createArrayNode();
    messages.addObject().put("role", "system").put("content", instructions);
    if (original != null && original.isArray()) {
      for (JsonNode message : original) messages.add(message);
    }
    upstream.set("messages", messages);
  }

  /**
   * Tell the model that this answer is not grounded in enterprise knowledge.
   *
   * <p>Earlier grounded answers in the session opened with source blockquotes, so
   * without this instruction the model imitates them and repeats the gateway's own
   * notice, the unmatched-knowledge line, and the generic-reference disclaimer.</p>
   */
  private void augmentKnowledgeOff(ObjectNode upstream) {
    String instructions = """
        本次回答不使用企业知识库：用户已关闭知识库检索。
        直接使用通用知识回答，并从正文开始。
        不要输出任何来源、引用或检索状态标注（例如【来源：…】），不要提及知识库是否检索到内容。
        不要照抄历史回答里的来源行。
        """;
    JsonNode original = upstream.get("messages");
    var messages = objectMapper.createArrayNode();
    messages.addObject().put("role", "system").put("content", instructions);
    if (original != null && original.isArray()) {
      for (JsonNode message : original) messages.add(message);
    }
    upstream.set("messages", messages);
  }

  private void augmentMessages(ObjectNode upstream, List<KnowledgeSearchHit> hits) {
    List<KnowledgeSearchHit> accessible = hits.stream().filter(KnowledgeSearchHit::baseAccessible).toList();
    if (accessible.isEmpty()) return;
    StringBuilder context = new StringBuilder();
    int index = 1;
    for (KnowledgeSearchHit hit : accessible) {
      context.append('[').append(index++).append("] 知识库：").append(hit.baseName())
          .append(" / 文档：").append(hit.fileName())
          .append(" / 第 ").append(hit.chunkIndex() + 1).append(" 分块\n")
          .append(hit.content()).append("\n\n");
    }
    String instructions = """
        你是企业知识库助手。回答必须严格依据下面提供的知识库资料，不得编造资料中没有的内容。
        如果资料不足以回答，必须明确说明“知识库中没有找到足够信息”。
        禁止在回答中询问用户是否需要补充回答；前端会单独展示补充按钮。
        不要输出资料之外的常识作为确定事实。

        知识库资料：
        """ + context;
    JsonNode original = upstream.get("messages");
    var messages = objectMapper.createArrayNode();
    messages.addObject().put("role", "system").put("content", instructions);
    if (original != null && original.isArray()) {
      for (JsonNode message : original) messages.add(message);
    }
    upstream.set("messages", messages);
  }

  /**
   * Remove the gateway's own notice lines from earlier assistant turns before forwarding.
   *
   * <p>The gateway prepends source labels and retrieval notices to answers, and those
   * answers become conversation history. A model treats that block as the answer format
   * and repeats it, so every grounded answer bred another copy in later answers. The
   * notices are transport metadata that the client already received; the forwarded
   * conversation keeps only the answer body.</p>
   */
  private static void stripGatewayNotices(JsonNode messages) {
    if (!messages.isArray()) return;
    for (JsonNode message : messages) {
      if (!(message instanceof ObjectNode object)) continue;
      if (!"assistant".equals(message.path("role").asString(""))) continue;
      JsonNode content = object.get("content");
      if (content != null && content.isString()) {
        object.put("content", withoutNotices(content.asString()));
      }
    }
  }

  /** Drop the leading notice block and the trailing supplement offer from one answer. */
  private static String withoutNotices(String text) {
    String[] lines = text.split("\n", -1);
    int start = 0;
    while (start < lines.length) {
      String line = lines[start].trim();
      if (line.isEmpty() || isNoticeLine(line)) {
        start++;
        continue;
      }
      break;
    }
    int end = lines.length;
    while (end > start) {
      String line = lines[end - 1].trim();
      if (line.isEmpty() || line.startsWith("以上回答来自知识库")) {
        end--;
        continue;
      }
      break;
    }
    if (start == 0 && end == lines.length) return text;
    return String.join("\n", java.util.Arrays.copyOfRange(lines, start, end));
  }

  /** Whether one blockquote line belongs to a gateway notice rather than to the answer. */
  private static boolean isNoticeLine(String line) {
    if (!line.startsWith(">")) return false;
    String body = line.substring(1).trim();
    return body.startsWith("【来源")
        || body.startsWith("【AI补充内容")
        || body.equals("当前知识库未检索到匹配规范。")
        || body.startsWith("以下内容仅为通用参考")
        || body.startsWith("本次未使用知识库内容")
        || body.contains("（无访问权限，仅显示来源）")
        || body.startsWith("[") && body.contains("](#knowledge?");
  }

  private String sourcePrefix(List<KnowledgeSearchHit> hits) {
    if (hits.isEmpty()) {
      return "> 当前知识库未检索到匹配规范。\n\n> 以下内容仅为通用参考，不可作为公司执行标准。\n\n";
    }
    StringBuilder note = new StringBuilder("> 【来源：企业知识库】\n");
    java.util.Set<String> documents = new java.util.HashSet<>();
    for (KnowledgeSearchHit hit : hits) {
      if (!documents.add(hit.documentId())) continue;
      if (!hit.baseAccessible()) {
        note.append("> ").append(hit.baseName()).append(" / ").append(hit.fileName())
            .append("（无访问权限，仅显示来源）\n");
        continue;
      }
      note.append("> [").append(hit.baseName()).append(" / ").append(hit.fileName()).append("]")
          .append("(#knowledge?base=").append(encode(hit.baseId()))
          .append("&doc=").append(encode(hit.documentId()))
          .append(")\n");
    }
    if (hits.stream().noneMatch(KnowledgeSearchHit::baseAccessible)) {
      note.append("> 本次未使用知识库内容，由大模型回答。\n");
    }
    return note.append('\n').toString();
  }

  private static String encode(String value) {
    return java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8);
  }

  private void sendPrefix(SseEmitter emitter, String prefix, String modelName) throws IOException {
    sendSyntheticContent(emitter, prefix, modelName);
  }

  private void sendSyntheticContent(SseEmitter emitter, String content, String modelName) throws IOException {
    if (content.isEmpty()) return;
    ObjectNode chunk = objectMapper.createObjectNode();
    chunk.put("id", "knowledge-source");
    chunk.put("object", "chat.completion.chunk");
    chunk.put("model", modelName);
    var choices = chunk.putArray("choices");
    var choice = choices.addObject();
    choice.put("index", 0);
    var delta = choice.putObject("delta");
    delta.put("role", "assistant");
    delta.put("content", content);
    choice.putNull("finish_reason");
    emitter.send(SseEmitter.event().data(objectMapper.writeValueAsString(chunk)));
  }

  private void forward(
      SseEmitter emitter,
      AtomicBoolean closed,
      URI uri,
      String apiKey,
      String payload,
      String orgId,
      String userId,
      String modelId,
      String sourcePrefix,
      String modelName,
      boolean grounded) {
    try {
      TokenUsage usage = null;
      HttpRequest request = HttpRequest.newBuilder(uri)
          .timeout(Duration.ofMinutes(5))
          .header("Authorization", "Bearer " + apiKey)
          .header("Content-Type", "application/json")
          .header("Accept", "text/event-stream")
          .POST(HttpRequest.BodyPublishers.ofString(payload))
          .build();
      HttpResponse<Stream<String>> response =
          client.send(request, HttpResponse.BodyHandlers.ofLines());
      try (Stream<String> lines = response.body()) {
        if (response.statusCode() >= 400) {
          String error = lines.collect(Collectors.joining("\n"));
          sendError(emitter, "chat_upstream_error", truncate(error));
          emitter.complete();
          return;
        }
        sendPrefix(emitter, sourcePrefix, modelName);
        Iterator<String> iterator = lines.iterator();
        while (iterator.hasNext() && !closed.get()) {
          String line = iterator.next();
          if (!line.startsWith("data:")) {
            continue;
          }
          String data = line.substring(5).trim();
          if (data.isEmpty()) {
            continue;
          }
          TokenUsage parsed = parseUsage(data);
          if (parsed != null) {
            usage = parsed;
          }
          if ("[DONE]".equals(data)) {
            if (grounded && !closed.get()) {
              sendSyntheticContent(emitter, "\n\n以上回答来自知识库，是否需要我使用大模型的能力补充回答？", modelName);
            }
            emitter.send(SseEmitter.event().data(data));
            break;
          }
          emitter.send(SseEmitter.event().data(data));
        }
        if (!closed.get()) {
          recordUsage(orgId, userId, modelId, usage);
          emitter.complete();
        }
      }
    } catch (InterruptedException error) {
      Thread.currentThread().interrupt();
      fail(emitter, "chat_interrupted", "Upstream request was interrupted");
    } catch (Exception error) {
      fail(emitter, "chat_upstream_failed", safeMessage(error));
    }
  }

  private void recordUsage(String orgId, String userId, String modelId, TokenUsage usage) {
    try {
      usageService.record(orgId, userId, modelId, usage);
    } catch (Exception error) {
      LOG.warn("Unable to record model usage for {}: {}", modelId, error.getMessage());
    }
  }

  private TokenUsage parseUsage(String data) {
    if ("[DONE]".equals(data)) {
      return null;
    }
    try {
      JsonNode usage = objectMapper.readTree(data).path("usage");
      if (!usage.isObject()) {
        return null;
      }
      return new TokenUsage(
          usage.path("prompt_tokens").asLong(0),
          usage.path("completion_tokens").asLong(0),
          usage.path("total_tokens").asLong(0));
    } catch (Exception error) {
      return null;
    }
  }

  private void fail(SseEmitter emitter, String code, String message) {
    try {
      sendError(emitter, code, message);
      emitter.complete();
    } catch (Exception ignored) {
      emitter.completeWithError(new IllegalStateException(message));
    }
  }

  private void sendError(SseEmitter emitter, String code, String message) throws IOException {
    String json = objectMapper.writeValueAsString(
        Map.of("error", Map.of("code", code, "message", message)));
    emitter.send(SseEmitter.event().name("error").data(json));
  }

  private static void cancel(AtomicReference<Future<?>> task) {
    Future<?> future = task.get();
    if (future != null) {
      future.cancel(true);
    }
  }

  private static String safeMessage(Exception error) {
    return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
  }

  private static String truncate(String value) {
    if (value == null) {
      return "";
    }
    return value.length() <= 2000 ? value : value.substring(0, 2000);
  }

  /** Stops gateway workers on shutdown. */
  @PreDestroy
  public void shutdown() {
    executor.shutdownNow();
  }
}
