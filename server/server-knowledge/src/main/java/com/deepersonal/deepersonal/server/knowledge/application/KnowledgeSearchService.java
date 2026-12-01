package com.deepersonal.deepersonal.server.knowledge.application;

import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeBase;
import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeSearchHit;
import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeUser;
import com.deepersonal.deepersonal.server.knowledge.infrastructure.KnowledgeMapper;
import com.deepersonal.deepersonal.server.knowledge.infrastructure.KnowledgeSearchRow;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Finds knowledge chunks for chat grounding. */
@Service
public class KnowledgeSearchService {

  private static final int SNIPPET_LIMIT = 600;
  private static final int CANDIDATE_LIMIT = 100;

  private final KnowledgeMapper mapper;
  private final KnowledgeAccess access;

  /**
   * Creates the search service.
   *
   * @param mapper knowledge mapper
   * @param access permission resolver
   */
  public KnowledgeSearchService(KnowledgeMapper mapper, KnowledgeAccess access) {
    this.mapper = mapper;
    this.access = access;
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
    Map<String, KnowledgeSearchRow> matches = new LinkedHashMap<>();
    for (String candidate : candidateQueries(normalized)) {
      for (KnowledgeSearchRow row : mapper.searchChunks(orgId, candidate, CANDIDATE_LIMIT)) {
        matches.putIfAbsent(row.getChunkId(), row);
      }
      if (!matches.isEmpty()) break;
    }
    return matches.values().stream()
        .map(row -> toHit(user, row))
        .limit(limit)
        .toList();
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

  private KnowledgeSearchHit toHit(KnowledgeUser user, KnowledgeSearchRow row) {
    KnowledgeBase base = new KnowledgeBase(
        row.getBaseId(), user.orgId(), row.getDepartmentId(), row.getOwnerId(), "", "", row.getBaseName(),
        "", row.getVisibility(), "ACTIVE", 0, null);
    boolean accessible = access.canRead(user, base);
    String content = accessible ? snippet(row.getContent()) : "";
    return new KnowledgeSearchHit(
        row.getBaseId(), row.getBaseName(), accessible, row.getDocumentId(), row.getFileName(),
        row.getChunkId(), row.getChunkIndex() == null ? 0 : row.getChunkIndex(), content);
  }

  private static String snippet(String content) {
    if (content == null) return "";
    String compact = content.replaceAll("\\s+", " ").trim();
    return compact.length() > SNIPPET_LIMIT ? compact.substring(0, SNIPPET_LIMIT) : compact;
  }
}
