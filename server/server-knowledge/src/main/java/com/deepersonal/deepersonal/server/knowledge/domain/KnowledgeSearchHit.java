package com.deepersonal.deepersonal.server.knowledge.domain;

/**
 * One retrieved knowledge chunk.
 *
 * @param baseId knowledge base id
 * @param baseName knowledge base name
 * @param baseAccessible whether the caller may open the base
 * @param documentId document id
 * @param fileName document name
 * @param chunkId chunk id
 * @param chunkIndex zero-based chunk index
 * @param content chunk content, empty when the base is not accessible
 * @param score combined retrieval score
 */
public record KnowledgeSearchHit(
    String baseId,
    String baseName,
    boolean baseAccessible,
    String documentId,
    String fileName,
    String chunkId,
    int chunkIndex,
    String content,
    double score) {
}
