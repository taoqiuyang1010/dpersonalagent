package com.deepersonal.deepersonal.server.knowledge.infrastructure;

import java.time.Instant;

/** MyBatis row for a knowledge base joined with owner and department names. */
public class KnowledgeBaseRow {
  private String id;
  private String orgId;
  private String departmentId;
  private String ownerId;
  private String ownerName;
  private String departmentName;
  private String name;
  private String description;
  private String visibility;
  private String status;
  private Long documentCount;
  private Instant updatedAt;

  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getOrgId() { return orgId; }
  public void setOrgId(String value) { orgId = value; }
  public String getDepartmentId() { return departmentId; }
  public void setDepartmentId(String value) { departmentId = value; }
  public String getOwnerId() { return ownerId; }
  public void setOwnerId(String value) { ownerId = value; }
  public String getOwnerName() { return ownerName; }
  public void setOwnerName(String value) { ownerName = value; }
  public String getDepartmentName() { return departmentName; }
  public void setDepartmentName(String value) { departmentName = value; }
  public String getName() { return name; }
  public void setName(String value) { name = value; }
  public String getDescription() { return description; }
  public void setDescription(String value) { description = value; }
  public String getVisibility() { return visibility; }
  public void setVisibility(String value) { visibility = value; }
  public String getStatus() { return status; }
  public void setStatus(String value) { status = value; }
  public Long getDocumentCount() { return documentCount; }
  public void setDocumentCount(Long value) { documentCount = value; }
  public Instant getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(Instant value) { updatedAt = value; }
}
