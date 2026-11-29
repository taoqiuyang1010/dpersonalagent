package com.deepersonal.deepersonal.server.model.infrastructure;

import java.time.Instant;

/** MyBatis row for the admin usage query. */
public class UsageRow {

  private String userId;
  private String login;
  private String displayName;
  private String modelId;
  private String modelDisplayName;
  private long promptTokens;
  private long completionTokens;
  private long totalTokens;
  private long requestCount;
  private Instant updatedAt;

  public String getUserId() {
    return userId;
  }

  public void setUserId(String userId) {
    this.userId = userId;
  }

  public String getLogin() {
    return login;
  }

  public void setLogin(String login) {
    this.login = login;
  }

  public String getDisplayName() {
    return displayName;
  }

  public void setDisplayName(String displayName) {
    this.displayName = displayName;
  }

  public String getModelId() {
    return modelId;
  }

  public void setModelId(String modelId) {
    this.modelId = modelId;
  }

  public String getModelDisplayName() {
    return modelDisplayName;
  }

  public void setModelDisplayName(String modelDisplayName) {
    this.modelDisplayName = modelDisplayName;
  }

  public long getPromptTokens() {
    return promptTokens;
  }

  public void setPromptTokens(long promptTokens) {
    this.promptTokens = promptTokens;
  }

  public long getCompletionTokens() {
    return completionTokens;
  }

  public void setCompletionTokens(long completionTokens) {
    this.completionTokens = completionTokens;
  }

  public long getTotalTokens() {
    return totalTokens;
  }

  public void setTotalTokens(long totalTokens) {
    this.totalTokens = totalTokens;
  }

  public long getRequestCount() {
    return requestCount;
  }

  public void setRequestCount(long requestCount) {
    this.requestCount = requestCount;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
  }
}
