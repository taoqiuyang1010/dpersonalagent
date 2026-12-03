package com.deepersonal.deepersonal.server.knowledge.application;

import com.deepersonal.deepersonal.server.knowledge.infrastructure.KnowledgeChunkEmbeddingRow;
import com.deepersonal.deepersonal.server.knowledge.infrastructure.KnowledgeMapper;
import jakarta.annotation.PreDestroy;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/** Rebuilds embeddings for existing knowledge chunks. */
@Service
public class KnowledgeReindexService {

  private static final int BATCH_SIZE = 10;
  private static final Logger LOG = LoggerFactory.getLogger(KnowledgeReindexService.class);

  private final KnowledgeMapper mapper;
  private final KnowledgeEmbeddingClient embeddings;
  private final ObjectMapper objectMapper;
  private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
    Thread thread = new Thread(runnable, "knowledge-reindex");
    thread.setDaemon(true);
    return thread;
  });
  private final AtomicBoolean running = new AtomicBoolean(false);
  private volatile int processed;
  private volatile String error = "";

  /**
   * Creates the reindex service.
   *
   * @param mapper knowledge mapper
   * @param embeddings embedding client
   * @param objectMapper JSON mapper
   */
  public KnowledgeReindexService(
      KnowledgeMapper mapper,
      KnowledgeEmbeddingClient embeddings,
      ObjectMapper objectMapper) {
    this.mapper = mapper;
    this.embeddings = embeddings;
    this.objectMapper = objectMapper;
  }

  /**
   * Starts a background rebuild unless one is already running.
   *
   * @param orgId organization id
   * @return current progress
   */
  public ReindexProgress start(String orgId) {
    if (running.compareAndSet(false, true)) {
      processed = 0;
      error = "";
      executor.submit(() -> rebuild(orgId));
    }
    return progress(orgId);
  }

  /**
   * Reads current progress.
   *
   * @param orgId organization id
   * @return current progress
   */
  public ReindexProgress progress(String orgId) {
    long total = mapper.countChunks(orgId);
    long embedded = mapper.countEmbeddedChunks(orgId);
    return new ReindexProgress(running.get(), processed, total, embedded, error);
  }

  private void rebuild(String orgId) {
    try {
      while (true) {
        List<KnowledgeChunkEmbeddingRow> rows = mapper.findChunksWithoutEmbedding(orgId, BATCH_SIZE);
        if (rows.isEmpty()) break;
        EmbeddingResult result;
        try {
          result = embeddings.embed(orgId, rows.stream().map(KnowledgeChunkEmbeddingRow::getContent).toList());
        } catch (Exception first) {
          result = embeddings.embed(orgId, rows.stream().map(KnowledgeChunkEmbeddingRow::getContent).toList());
        }
        if (result.vectors().size() != rows.size()) {
          throw new IllegalStateException("Embedding 返回数量不匹配");
        }
        for (int index = 0; index < rows.size(); index++) {
          double[] vector = result.vectors().get(index);
          mapper.updateChunkEmbedding(
              rows.get(index).getId(),
              objectMapper.writeValueAsString(vector),
              result.model(),
              vector.length);
          processed++;
        }
      }
    } catch (Exception failure) {
      error = failure.getMessage() == null ? "重建向量索引失败" : failure.getMessage();
      LOG.warn("Knowledge reindex failed for {}: {}", orgId, error);
    } finally {
      running.set(false);
    }
  }

  /** Stops the background executor during shutdown. */
  @PreDestroy
  public void shutdown() {
    executor.shutdownNow();
  }

  /**
   * Reindex progress.
   *
   * @param running whether a rebuild is active
   * @param processed chunks processed in this run
   * @param total ready chunks
   * @param embedded chunks with embeddings
   * @param error last failure, or empty
   */
  public record ReindexProgress(boolean running, int processed, long total, long embedded, String error) {
  }
}
