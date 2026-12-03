package com.deepersonal.deepersonal.server.knowledge.application;

import com.deepersonal.deepersonal.server.knowledge.infrastructure.KnowledgeDocumentRow;
import com.deepersonal.deepersonal.server.knowledge.infrastructure.KnowledgeMapper;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/** Parses a document into chunks and updates its state asynchronously. */
@Service
public class KnowledgeIngestionService {

  private static final int CHUNK_SIZE = 800;
  private static final int CHUNK_OVERLAP = 100;
  private static final Logger LOG = LoggerFactory.getLogger(KnowledgeIngestionService.class);

  private final KnowledgeMapper mapper;
  private final KnowledgeStorage storage;
  private final KnowledgeParser parser;
  private final KnowledgeEmbeddingClient embeddings;
  private final ObjectMapper objectMapper;

  /**
   * Creates the ingestion service.
   *
   * @param mapper knowledge mapper
   * @param storage document storage
   * @param parser text parser
   * @param embeddings Qwen embedding client
   * @param objectMapper JSON mapper
   */
  public KnowledgeIngestionService(
      KnowledgeMapper mapper,
      KnowledgeStorage storage,
      KnowledgeParser parser,
      KnowledgeEmbeddingClient embeddings,
      ObjectMapper objectMapper) {
    this.mapper = mapper;
    this.storage = storage;
    this.parser = parser;
    this.embeddings = embeddings;
    this.objectMapper = objectMapper;
  }

  /**
   * Starts parsing in the background.
   *
   * @param document uploaded document
   */
  public void start(KnowledgeDocumentRow document) {
    CompletableFuture.runAsync(() -> ingest(document));
  }

  private void ingest(KnowledgeDocumentRow document) {
    String extension = KnowledgeStorage.extension(document.getFileName());
    try {
      Path path = storage.resolve(document.getStorageKey());
      String text = parser.extract(path, extension);
      List<String> chunks = chunks(text);
      List<double[]> vectors = new ArrayList<>();
      try {
        for (int start = 0; start < chunks.size(); start += 10) {
          EmbeddingResult result = embeddings.embed(
              document.getOrgId(), chunks.subList(start, Math.min(start + 10, chunks.size())));
          vectors.addAll(result.vectors());
        }
      } catch (Exception error) {
        LOG.warn("Knowledge embedding unavailable for {}: {}", document.getFileName(), error.getMessage());
        vectors.clear();
      }
      mapper.deleteChunks(document.getId());
      for (int index = 0; index < chunks.size(); index++) {
        String content = chunks.get(index);
        int tokens = Math.max(1, content.length() / 4);
        double[] vector = vectors.size() == chunks.size() ? vectors.get(index) : null;
        mapper.insertChunk(
            UUID.randomUUID().toString(),
            document.getId(),
            document.getOrgId(),
            index,
            content,
            tokens,
            vector == null ? null : objectMapper.writeValueAsString(vector),
            vector == null ? null : embeddings.model(document.getOrgId()),
            vector == null ? null : vector.length,
            Instant.now());
      }
      mapper.updateDocumentState(document.getId(), "READY", chunks.size(), null, Instant.now());
    } catch (Exception error) {
      String reason = error.getMessage() == null ? "解析失败" : error.getMessage();
      mapper.updateDocumentState(document.getId(), "FAILED", 0,
          reason.length() > 480 ? reason.substring(0, 480) : reason, Instant.now());
    }
  }

  private static List<String> chunks(String text) {
    List<String> result = new ArrayList<>();
    if (text == null || text.isBlank()) return result;
    int start = 0;
    while (start < text.length()) {
      int end = Math.min(text.length(), start + CHUNK_SIZE);
      String chunk = text.substring(start, end).trim();
      if (!chunk.isEmpty()) result.add(chunk);
      if (end == text.length()) break;
      start = Math.max(end - CHUNK_OVERLAP, start + 1);
    }
    return result;
  }
}
