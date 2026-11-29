package com.deepersonal.deepersonal.server.model.infrastructure;

import java.time.Instant;

/** MyBatis row for {@code model_access_rule}. */
public class AccessRuleRow {

  private String id;
  private String orgId;
  private String modelId;
  private String subjectType;
  private String subjectId;
  private Long tokenQuota;
  private boolean enabled;
  private Instant createdAt;

  public String getId() {
    return id;
  }

  public void setId(String id) {
    this.id = id;
  }

  public String getOrgId() {
    return orgId;
  }

  public void setOrgId(String orgId) {
    this.orgId = orgId;
  }

  public String getModelId() {
    return modelId;
  }

  public void setModelId(String modelId) {
    this.modelId = modelId;
  }

  public String getSubjectType() {
    return subjectType;
  }

  public void setSubjectType(String subjectType) {
    this.subjectType = subjectType;
  }

  public String getSubjectId() {
    return subjectId;
  }

  public void setSubjectId(String subjectId) {
    this.subjectId = subjectId;
  }

  public Long getTokenQuota() {
    return tokenQuota;
  }

  public void setTokenQuota(Long tokenQuota) {
    this.tokenQuota = tokenQuota;
  }

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }
}
