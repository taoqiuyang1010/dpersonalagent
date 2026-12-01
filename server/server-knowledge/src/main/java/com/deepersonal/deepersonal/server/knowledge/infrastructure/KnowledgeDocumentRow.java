package com.deepersonal.deepersonal.server.knowledge.infrastructure;

import java.time.Instant;

/** MyBatis row for a knowledge document joined with its uploader. */
public class KnowledgeDocumentRow {
  private String id;
  private String knowledgeBaseId;
  private String orgId;
  private String uploadedBy;
  private String uploaderName;
  private String fileName;
  private String mimeType;
  private Long sizeBytes;
  private String storageKey;
  private String status;
  private Integer chunkCount;
  private String failureReason;
  private Instant createdAt;
  private Instant updatedAt;

  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getKnowledgeBaseId() { return knowledgeBaseId; }
  public void setKnowledgeBaseId(String value) { knowledgeBaseId = value; }
  public String getOrgId() { return orgId; }
  public void setOrgId(String value) { orgId = value; }
  public String getUploadedBy() { return uploadedBy; }
  public void setUploadedBy(String value) { uploadedBy = value; }
  public String getUploaderName() { return uploaderName; }
  public void setUploaderName(String value) { uploaderName = value; }
  public String getFileName() { return fileName; }
  public void setFileName(String value) { fileName = value; }
  public String getMimeType() { return mimeType; }
  public void setMimeType(String value) { mimeType = value; }
  public Long getSizeBytes() { return sizeBytes; }
  public void setSizeBytes(Long value) { sizeBytes = value; }
  public String getStorageKey() { return storageKey; }
  public void setStorageKey(String value) { storageKey = value; }
  public String getStatus() { return status; }
  public void setStatus(String value) { status = value; }
  public Integer getChunkCount() { return chunkCount; }
  public void setChunkCount(Integer value) { chunkCount = value; }
  public String getFailureReason() { return failureReason; }
  public void setFailureReason(String value) { failureReason = value; }
  public Instant getCreatedAt() { return createdAt; }
  public void setCreatedAt(Instant value) { createdAt = value; }
  public Instant getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(Instant value) { updatedAt = value; }
}
