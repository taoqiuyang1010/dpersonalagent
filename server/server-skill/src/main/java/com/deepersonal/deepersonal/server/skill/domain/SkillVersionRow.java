package com.deepersonal.deepersonal.server.skill.domain;

import java.time.LocalDateTime;

/** Persisted SKILL version row. */
public class SkillVersionRow {
  private String id;
  private String skillId;
  private Integer version;
  private String content;
  private String changeNote;
  private String status;
  private String reviewComment;
  private String createdBy;
  private LocalDateTime createdAt;
  private LocalDateTime publishedAt;

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getSkillId() { return skillId; }
  public void setSkillId(String skillId) { this.skillId = skillId; }
  public Integer getVersion() { return version; }
  public void setVersion(Integer version) { this.version = version; }
  public String getContent() { return content; }
  public void setContent(String content) { this.content = content; }
  public String getChangeNote() { return changeNote; }
  public void setChangeNote(String changeNote) { this.changeNote = changeNote; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public String getReviewComment() { return reviewComment; }
  public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
  public String getCreatedBy() { return createdBy; }
  public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
  public LocalDateTime getPublishedAt() { return publishedAt; }
  public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
}
