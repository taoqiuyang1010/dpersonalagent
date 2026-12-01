package com.deepersonal.deepersonal.server.knowledge.domain;

import java.time.Instant;

/**
 * One uploaded document.
 *
 * @param id document id
 * @param knowledgeBaseId owning knowledge base
 * @param orgId organization id
 * @param uploadedBy uploader user id
 * @param uploaderName uploader display name
 * @param fileName original file name
 * @param mimeType MIME type
 * @param sizeBytes file size
 * @param storageKey local storage key
 * @param status PARSING, READY, FAILED, or DELETED
 * @param chunkCount generated chunk count
 * @param failureReason readable failure reason
 * @param createdAt upload instant
 * @param updatedAt last update instant
 */
public record KnowledgeDocument(
    String id,
    String knowledgeBaseId,
    String orgId,
    String uploadedBy,
    String uploaderName,
    String fileName,
    String mimeType,
    long sizeBytes,
    String storageKey,
    String status,
    int chunkCount,
    String failureReason,
    Instant createdAt,
    Instant updatedAt) {
}
