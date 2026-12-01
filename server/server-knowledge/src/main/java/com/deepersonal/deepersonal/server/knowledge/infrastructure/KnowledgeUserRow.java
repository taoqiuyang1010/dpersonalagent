package com.deepersonal.deepersonal.server.knowledge.infrastructure;

/** MyBatis row for the knowledge actor. */
public class KnowledgeUserRow {
  private String id;
  private String orgId;
  private String departmentId;
  private Boolean admin;

  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getOrgId() { return orgId; }
  public void setOrgId(String value) { orgId = value; }
  public String getDepartmentId() { return departmentId; }
  public void setDepartmentId(String value) { departmentId = value; }
  public Boolean getAdmin() { return admin; }
  public void setAdmin(Boolean value) { admin = value; }
}
