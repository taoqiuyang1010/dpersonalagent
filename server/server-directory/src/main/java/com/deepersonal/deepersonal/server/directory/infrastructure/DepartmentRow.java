package com.deepersonal.deepersonal.server.directory.infrastructure;

/** MyBatis row for {@code department}. */
public class DepartmentRow {

  private String id;
  private String parentId;
  private String name;
  private String code;
  private Integer sortOrder;
  private String status;
  private Long memberCount;

  public String getId() {
    return id;
  }

  public void setId(String id) {
    this.id = id;
  }

  public String getParentId() {
    return parentId;
  }

  public void setParentId(String parentId) {
    this.parentId = parentId;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getCode() {
    return code;
  }

  public void setCode(String code) {
    this.code = code;
  }

  public Integer getSortOrder() {
    return sortOrder;
  }

  public void setSortOrder(Integer sortOrder) {
    this.sortOrder = sortOrder;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public Long getMemberCount() {
    return memberCount;
  }

  public void setMemberCount(Long memberCount) {
    this.memberCount = memberCount;
  }
}
