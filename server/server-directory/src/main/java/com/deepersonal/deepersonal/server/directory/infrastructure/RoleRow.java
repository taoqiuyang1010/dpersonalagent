package com.deepersonal.deepersonal.server.directory.infrastructure;

/** MyBatis row for {@code app_role}. */
public class RoleRow {

  private String id;
  private String orgId;
  private String code;
  private String name;
  private String description;
  private Long userCount;

  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getOrgId() { return orgId; }
  public void setOrgId(String value) { orgId = value; }
  public String getCode() { return code; }
  public void setCode(String value) { code = value; }
  public String getName() { return name; }
  public void setName(String value) { name = value; }
  public String getDescription() { return description; }
  public void setDescription(String value) { description = value; }
  public Long getUserCount() { return userCount; }
  public void setUserCount(Long value) { userCount = value; }
}
