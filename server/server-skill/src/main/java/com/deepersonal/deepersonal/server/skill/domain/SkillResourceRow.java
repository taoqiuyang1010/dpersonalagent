package com.deepersonal.deepersonal.server.skill.domain;

import java.time.LocalDateTime;

/** Persisted SKILL resource row. */
public class SkillResourceRow {
  private String id;
  private String versionId;
  private String fileName;
  private String mimeType;
  private Long sizeBytes;
  private byte[] content;
  private LocalDateTime createdAt;

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getVersionId() { return versionId; }
  public void setVersionId(String versionId) { this.versionId = versionId; }
  public String getFileName() { return fileName; }
  public void setFileName(String fileName) { this.fileName = fileName; }
  public String getMimeType() { return mimeType; }
  public void setMimeType(String mimeType) { this.mimeType = mimeType; }
  public Long getSizeBytes() { return sizeBytes; }
  public void setSizeBytes(Long sizeBytes) { this.sizeBytes = sizeBytes; }
  public byte[] getContent() { return content; }
  public void setContent(byte[] content) { this.content = content; }
  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
