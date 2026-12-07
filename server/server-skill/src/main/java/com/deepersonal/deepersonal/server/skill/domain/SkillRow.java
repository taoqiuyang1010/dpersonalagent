package com.deepersonal.deepersonal.server.skill.domain;

import java.time.LocalDateTime;

/** Persisted SKILL definition row. */
public class SkillRow {
  private String id;
  private String orgId;
  private String ownerId;
  private String name;
  private String displayName;
  private String description;
  private String whenToUse;
  private String category;
  private String visibility;
  private String status;
  private Integer currentVersion;
  private Integer pendingVersion;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getOrgId() { return orgId; }
  public void setOrgId(String orgId) { this.orgId = orgId; }
  public String getOwnerId() { return ownerId; }
  public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
  public String getName() { return name; }
  public void setName(String name) { this.name = name; }
  public String getDisplayName() { return displayName; }
  public void setDisplayName(String displayName) { this.displayName = displayName; }
  public String getDescription() { return description; }
  public void setDescription(String description) { this.description = description; }
  public String getWhenToUse() { return whenToUse; }
  public void setWhenToUse(String whenToUse) { this.whenToUse = whenToUse; }
  public String getCategory() { return category; }
  public void setCategory(String category) { this.category = category; }
  public String getVisibility() { return visibility; }
  public void setVisibility(String visibility) { this.visibility = visibility; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public Integer getCurrentVersion() { return currentVersion; }
  public void setCurrentVersion(Integer currentVersion) { this.currentVersion = currentVersion; }
  public Integer getPendingVersion() { return pendingVersion; }
  public void setPendingVersion(Integer pendingVersion) { this.pendingVersion = pendingVersion; }
  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
  public LocalDateTime getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
