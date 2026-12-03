package com.deepersonal.deepersonal.server.knowledge.infrastructure;

/** One existing chunk awaiting embedding. */
public class KnowledgeChunkEmbeddingRow {
  private String id;
  private String content;

  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getContent() { return content; }
  public void setContent(String value) { content = value; }
}
