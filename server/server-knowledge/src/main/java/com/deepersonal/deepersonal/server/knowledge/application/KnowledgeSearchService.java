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
import org.springframework.beans.factory.annotation.Value;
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
  private final double threshold;

  /**
   * Creates the search service.
   *
   * @param mapper knowledge mapper
   * @param access permission resolver
   * @param embeddings embedding client
   * @param objectMapper JSON mapper
   * @param threshold global relevance threshold
   */
  public KnowledgeSearchService(
      KnowledgeMapper mapper,
      KnowledgeAccess access,
      KnowledgeEmbeddingClient embeddings,
      ObjectMapper objectMapper,
      @Value("${knowledge.rag.threshold:0.65}") double threshold) {
    this.mapper = mapper;
    this.access = access;
    this.embeddings = embeddings;
    this.objectMapper = objectMapper;
    this.threshold = threshold;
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
    int limit = Math.min(Math.max(topK, 1), 10);
    List<String> candidates = candidateQueries(normalized);
    Map<String, KnowledgeSearchRow> keywordRows = new LinkedHashMap<>();
    for (String candidate : candidates) {
      for (KnowledgeSearchRow row : mapper.searchChunks(orgId, candidate, CANDIDATE_LIMIT)) {
        keywordRows.putIfAbsent(row.getChunkId(), row);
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
        KnowledgeSearchHit hit = toVectorHit(user, item.row(), item.score());
        Candidate existing = merged.get(item.row().getChunkId());
        if (existing == null) merged.put(item.row().getChunkId(), new Candidate(hit, Integer.MAX_VALUE, item.score(), vectorRank++));
        else merged.put(item.row().getChunkId(), new Candidate(existing.hit(), existing.keywordRank(), item.score(), vectorRank++));
      }
    }

    return merged.values().stream()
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
        .replaceAll("请问|请|帮我|根据|知识库|回答|一下|是什么|什么|怎么计算|如何计算|怎么|如何|多少|为什么|吗|呢|的|？|。|，|,|\\?", "")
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
