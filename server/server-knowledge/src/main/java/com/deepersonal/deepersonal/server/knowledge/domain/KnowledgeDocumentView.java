package com.deepersonal.deepersonal.server.knowledge.domain;

import java.time.Instant;

/**
 * Knowledge document returned to clients without a storage key.
 *
 * @param id document id
 * @param knowledgeBaseId base id
 * @param fileName file name
 * @param mimeType MIME type
 * @param sizeBytes file size
 * @param status PARSING, READY, FAILED, or DELETED
 * @param chunkCount chunk count
 * @param failureReason failure reason
 * @param uploadedBy uploader id
 * @param uploaderName uploader name
 * @param createdAt upload instant
 * @param updatedAt update instant
 */
public record KnowledgeDocumentView(
    String id,
    String knowledgeBaseId,
    String fileName,
    String mimeType,
    long sizeBytes,
    String status,
    int chunkCount,
    String failureReason,
    String uploadedBy,
    String uploaderName,
    Instant createdAt,
    Instant updatedAt) {
}
