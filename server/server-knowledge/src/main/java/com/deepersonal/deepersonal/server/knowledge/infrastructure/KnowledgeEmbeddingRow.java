package com.deepersonal.deepersonal.server.knowledge.infrastructure;

/** One chunk with its stored embedding for in-process cosine search. */
public class KnowledgeEmbeddingRow {
  private String baseId;
  private String baseName;
  private String visibility;
  private String ownerId;
  private String departmentId;
  private String documentId;
  private String fileName;
  private String chunkId;
  private Integer chunkIndex;
  private String content;
  private String embedding;

  public String getBaseId() { return baseId; }
  public void setBaseId(String value) { baseId = value; }
  public String getBaseName() { return baseName; }
  public void setBaseName(String value) { baseName = value; }
  public String getVisibility() { return visibility; }
  public void setVisibility(String value) { visibility = value; }
  public String getOwnerId() { return ownerId; }
  public void setOwnerId(String value) { ownerId = value; }
  public String getDepartmentId() { return departmentId; }
  public void setDepartmentId(String value) { departmentId = value; }
  public String getDocumentId() { return documentId; }
  public void setDocumentId(String value) { documentId = value; }
  public String getFileName() { return fileName; }
  public void setFileName(String value) { fileName = value; }
  public String getChunkId() { return chunkId; }
  public void setChunkId(String value) { chunkId = value; }
  public Integer getChunkIndex() { return chunkIndex; }
  public void setChunkIndex(Integer value) { chunkIndex = value; }
  public String getContent() { return content; }
  public void setContent(String value) { content = value; }
  public String getEmbedding() { return embedding; }
  public void setEmbedding(String value) { embedding = value; }
}
