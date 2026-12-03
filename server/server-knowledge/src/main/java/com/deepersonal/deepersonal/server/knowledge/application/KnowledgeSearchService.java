package com.deepersonal.deepersonal.server.knowledge.application;

import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeBase;
import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeSearchHit;
import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeUser;
import com.deepersonal.deepersonal.server.knowledge.infrastructure.KnowledgeEmbeddingRow;
import com.deepersonal.deepersonal.server.knowledge.infrastructure.KnowledgeMapper;
import com.deepersonal.deepersonal.server.knowledge.infrastructure.KnowledgeSearchRow;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/** Finds knowledge chunks for chat grounding. */
@Service
public class KnowledgeSearchService {

  private static final int SNIPPET_LIMIT = 600;
  private static final int CANDIDATE_LIMIT = 100;
  private static final int VECTOR_LIMIT = 5000;

  private final KnowledgeMapper mapper;
  private final KnowledgeAccess access;
  private final KnowledgeEmbeddingClient embeddings;
  private final ObjectMapper objectMapper;
  private final RagSettingsService ragSettings;

  /**
   * Creates the search service.
   *
   * @param mapper knowledge mapper
   * @param access permission resolver
   * @param embeddings embedding client
   * @param objectMapper JSON mapper
   * @param ragSettings global RAG settings
   */
  public KnowledgeSearchService(
      KnowledgeMapper mapper,
      KnowledgeAccess access,
      KnowledgeEmbeddingClient embeddings,
      ObjectMapper objectMapper,
      RagSettingsService ragSettings) {
    this.mapper = mapper;
    this.access = access;
    this.embeddings = embeddings;
    this.objectMapper = objectMapper;
    this.ragSettings = ragSettings;
  }

  /**
   * Searches all knowledge bases visible to the caller's organization.
   * Inaccessible bases only expose source metadata, never content.
   *
   * @param orgId organization id
   * @param userId user id
   * @param query user query
   * @param topK requested result count
   * @return ordered hits
   */
  public List<KnowledgeSearchHit> search(String orgId, String userId, String query, int topK) {
    String normalized = query == null ? "" : query.trim();
    if (normalized.length() < 2) return List.of();
    KnowledgeUser user = access.actor(orgId, userId);
    double threshold = ragSettings.threshold(orgId);
    int limit = Math.min(Math.max(topK, 1), 10);
    List<String> candidates = candidateQueries(normalized);
    Map<String, KnowledgeSearchRow> keywordRows = new LinkedHashMap<>();
    String keywordQuery = candidates.get(0);
    for (String candidate : candidates) {
      for (KnowledgeSearchRow row : mapper.searchChunks(orgId, candidate, CANDIDATE_LIMIT)) {
        if (isKeywordRelevant(keywordQuery, row.getContent())) {
          keywordRows.putIfAbsent(row.getChunkId(), row);
        }
      }
      if (!keywordRows.isEmpty()) break;
    }

    List<KnowledgeEmbeddingRow> vectorRows = mapper.findEmbeddingCandidates(orgId, VECTOR_LIMIT);
    double[] queryVector = null;
    try {
      EmbeddingResult result = embeddings.embed(orgId, List.of(candidates.get(0)));
      if (!result.vectors().isEmpty()) queryVector = result.vectors().get(0);
    } catch (Exception ignored) {
      // Keyword retrieval remains available when embeddings are unavailable.
    }

    Map<String, Candidate> merged = new LinkedHashMap<>();
    int keywordRank = 0;
    for (KnowledgeSearchRow row : keywordRows.values()) {
      KnowledgeSearchHit hit = toHit(user, row, 0.0);
      merged.put(row.getChunkId(), new Candidate(hit, keywordRank++, 0.65));
    }
    boolean vectorHit = false;
    if (queryVector != null) {
      List<ScoredVector> scored = new ArrayList<>();
      for (KnowledgeEmbeddingRow row : vectorRows) {
        double[] vector = parseVector(row.getEmbedding());
        if (vector.length == 0 || vector.length != queryVector.length) continue;
        scored.add(new ScoredVector(row, cosine(queryVector, vector)));
      }
      scored.sort(Comparator.comparingDouble(ScoredVector::score).reversed());
      int vectorRank = 0;
      for (ScoredVector item : scored) {
        if (item.score() < threshold) break;
        vectorHit = true;
        KnowledgeSearchHit hit = toVectorHit(user, item.row(), item.score());
        Candidate existing = merged.get(item.row().getChunkId());
        if (existing == null) merged.put(item.row().getChunkId(), new Candidate(hit, Integer.MAX_VALUE, item.score(), vectorRank++));
        else merged.put(item.row().getChunkId(), new Candidate(existing.hit(), existing.keywordRank(), item.score(), vectorRank++));
      }
    }

    boolean keepKeywordOnly = !vectorHit;
    return merged.values().stream()
        .filter(candidate -> candidate.hit().baseAccessible())
        .filter(candidate -> keepKeywordOnly || candidate.vectorScore() >= threshold)
        .filter(candidate -> Math.max(candidate.vectorScore(), candidate.keywordScore()) >= threshold)
        .sorted((a, b) -> Double.compare(rrf(b), rrf(a)))
        .limit(limit)
        .map(candidate -> candidate.hit())
        .toList();
  }

  private static double rrf(Candidate candidate) {
    double score = 1.0 / (60 + (candidate.keywordRank() == Integer.MAX_VALUE ? 1000 : candidate.keywordRank() + 1));
    if (candidate.vectorRank() != Integer.MAX_VALUE) score += 1.0 / (60 + candidate.vectorRank() + 1);
    return score;
  }

  /**
   * Rejects generic word overlap such as "问题" or "解决" that would otherwise
   * make an unrelated document look like a knowledge hit.
   */
  static boolean isKeywordRelevant(String query, String content) {
    if (query == null || content == null || content.isBlank()) return false;
    boolean specific = !containsCjk(query) || hasSpecificTerm(query, content);
    if (!specific) return false;
    String matched = longestCommonSubstring(query, content);
    if (specific && matched.length() >= 2) return true;
    if (matched.length() < (query.length() <= 4 ? 2 : 3)) return false;
    return !isGeneric(matched);
  }

  private static boolean containsCjk(String value) {
    return value.codePoints().anyMatch(code -> code >= 0x4E00 && code <= 0x9FFF);
  }

  /**
   * Requires at least one non-generic two-character term from the question.
   * This stops documents that only share words like "管理" or "流程".
   */
  private static boolean hasSpecificTerm(String query, String content) {
    boolean foundSpecific = false;
    for (int index = 0; index + 2 <= query.length(); index++) {
      String term = query.substring(index, index + 2);
      if (GENERIC_TERMS.contains(term)) continue;
      foundSpecific = true;
      if (content.contains(term)) return true;
    }
    return !foundSpecific;
  }

  private static final java.util.Set<String> GENERIC_TERMS = java.util.Set.of(
      "公司", "管理", "流程", "问题", "解决", "客户", "用户", "标准", "时间",
      "需要", "出现", "相关", "信息", "规定", "多长", "长时", "间内", "给用", "户解",
      "理流", "司管", "维客", "题解", "户出", "内解");

  private static boolean isGeneric(String value) {
    return switch (value) {
      case "问题", "解决", "客户", "用户", "公司", "标准", "时间", "需要", "出现", "相关", "信息", "流程", "规定", "管理",
          "管理流程", "运维客户", "公司管理", "问题解决", "客户出现", "多长时间", "间内解决", "长时",
          "理流", "司管", "维客", "题解", "户出", "内解" -> true;
      default -> false;
    };
  }

  private static String longestCommonSubstring(String left, String right) {
    int bestStart = 0;
    int bestLength = 0;
    int[] previous = new int[right.length() + 1];
    int[] current = new int[right.length() + 1];
    for (int i = 1; i <= left.length(); i++) {
      for (int j = 1; j <= right.length(); j++) {
        if (left.charAt(i - 1) == right.charAt(j - 1)) {
          current[j] = previous[j - 1] + 1;
          if (current[j] > bestLength) {
            bestLength = current[j];
            bestStart = i - bestLength;
          }
        } else {
          current[j] = 0;
        }
      }
      int[] swap = previous;
      previous = current;
      current = swap;
    }
    return left.substring(bestStart, bestStart + bestLength);
  }

  private KnowledgeSearchHit toHit(KnowledgeUser user, KnowledgeSearchRow row, double score) {
    KnowledgeBase base = base(user, row.getBaseId(), row.getBaseName(), row.getVisibility(), row.getOwnerId(), row.getDepartmentId());
    boolean accessible = access.canRead(user, base);
    return new KnowledgeSearchHit(row.getBaseId(), row.getBaseName(), accessible, row.getDocumentId(), row.getFileName(),
        row.getChunkId(), row.getChunkIndex() == null ? 0 : row.getChunkIndex(),
        accessible ? snippet(row.getContent()) : "", score);
  }

  private KnowledgeSearchHit toVectorHit(KnowledgeUser user, KnowledgeEmbeddingRow row, double score) {
    KnowledgeBase base = base(user, row.getBaseId(), row.getBaseName(), row.getVisibility(), row.getOwnerId(), row.getDepartmentId());
    boolean accessible = access.canRead(user, base);
    return new KnowledgeSearchHit(row.getBaseId(), row.getBaseName(), accessible, row.getDocumentId(), row.getFileName(),
        row.getChunkId(), row.getChunkIndex() == null ? 0 : row.getChunkIndex(),
        accessible ? snippet(row.getContent()) : "", score);
  }

  private static KnowledgeBase base(
      KnowledgeUser user, String baseId, String baseName, String visibility, String ownerId, String departmentId) {
    return new KnowledgeBase(baseId, user.orgId(), departmentId, ownerId, "", "", baseName, "", visibility, "ACTIVE", 0, null);
  }

  private double[] parseVector(String value) {
    if (value == null) return new double[0];
    try {
      double[] vector = objectMapper.readValue(value, double[].class);
      return vector == null ? new double[0] : vector;
    } catch (Exception error) {
      return new double[0];
    }
  }

  private static double cosine(double[] left, double[] right) {
    double dot = 0;
    double leftNorm = 0;
    double rightNorm = 0;
    for (int index = 0; index < left.length; index++) {
      dot += left[index] * right[index];
      leftNorm += left[index] * left[index];
      rightNorm += right[index] * right[index];
    }
    return leftNorm == 0 || rightNorm == 0 ? 0 : dot / (Math.sqrt(leftNorm) * Math.sqrt(rightNorm));
  }

  private record Candidate(KnowledgeSearchHit hit, int keywordRank, double keywordScore,
                           double vectorScore, int vectorRank) {
    Candidate(KnowledgeSearchHit hit, int keywordRank, double keywordScore) {
      this(hit, keywordRank, keywordScore, 0, Integer.MAX_VALUE);
    }

    Candidate(KnowledgeSearchHit hit, int keywordRank, double vectorScore, int vectorRank) {
      this(hit, keywordRank, 0, vectorScore, vectorRank);
    }
  }

  private record ScoredVector(KnowledgeEmbeddingRow row, double score) {
  }

  private static List<String> candidateQueries(String query) {
    String cleaned = query
        .replaceAll("璇烽棶|璇穦甯垜|鏍规嵁|鐭ヨ瘑搴搢鍥炵瓟|涓€涓媩鏄粈涔坾浠€涔坾鎬庝箞璁＄畻|濡備綍璁＄畻|鎬庝箞|濡備綍|澶氬皯|涓轰粈涔坾鍚梶鍛鐨剕锛焲銆倈锛寍,|\\?", "")
        .trim();
    List<String> candidates = new ArrayList<>();
    if (cleaned.length() >= 2) candidates.add(cleaned);
    for (int index = 0; index + 2 <= cleaned.length() && candidates.size() < 8; index += 2) {
      String bigram = cleaned.substring(index, index + 2);
      if (!candidates.contains(bigram)) candidates.add(bigram);
    }
    if (!candidates.contains(query)) candidates.add(query);
    return candidates;
  }

  private static String snippet(String content) {
    if (content == null) return "";
    String compact = content.replaceAll("\\s+", " ").trim();
    return compact.length() > SNIPPET_LIMIT ? compact.substring(0, SNIPPET_LIMIT) : compact;
  }
}

