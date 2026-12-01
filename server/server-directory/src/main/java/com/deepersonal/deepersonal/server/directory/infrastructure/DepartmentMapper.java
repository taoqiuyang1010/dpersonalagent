package com.deepersonal.deepersonal.server.directory.infrastructure;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** Reads and writes {@code department} rows for one organization. */
@Mapper
public interface DepartmentMapper {

  /**
   * Lists departments with direct member counts.
   *
   * @param orgId organization id
   * @return rows ordered by parent, sort order, and name
   */
  @Select("""
      SELECT d.id, d.parent_id, d.name, d.code, d.sort_order, d.status,
             (SELECT COUNT(*) FROM app_user u
              WHERE u.department_id = d.id AND u.status <> 'DELETED') AS member_count
      FROM department d
      WHERE d.org_id = #{orgId}
      ORDER BY d.parent_id, d.sort_order, d.name
      """)
  List<DepartmentRow> findByOrgId(@Param("orgId") String orgId);

  /**
   * Finds one department in an organization.
   *
   * @param orgId organization id
   * @param id department id
   * @return the row, or {@code null}
   */
  @Select("""
      SELECT d.id, d.parent_id, d.name, d.code, d.sort_order, d.status,
             (SELECT COUNT(*) FROM app_user u
              WHERE u.department_id = d.id AND u.status <> 'DELETED') AS member_count
      FROM department d
      WHERE d.org_id = #{orgId} AND d.id = #{id}
      """)
  DepartmentRow findById(@Param("orgId") String orgId, @Param("id") String id);

  /**
   * Checks a sibling name, excluding one row during rename.
   *
   * @param orgId organization id
   * @param parentId parent id, or null for root
   * @param name department name
   * @param excludeId row to exclude, or null
   * @return matching row count
   */
  @Select("""
      SELECT COUNT(*) FROM department
      WHERE org_id = #{orgId}
        AND name = #{name}
        AND ((parent_id IS NULL AND #{parentId} IS NULL) OR parent_id = #{parentId})
        AND (#{excludeId} IS NULL OR id <> #{excludeId})
      """)
  long countSiblingName(
      @Param("orgId") String orgId,
      @Param("parentId") String parentId,
      @Param("name") String name,
      @Param("excludeId") String excludeId);

  /**
   * Checks a department code, excluding one row during rename.
   *
   * @param orgId organization id
   * @param code department code
   * @param excludeId row to exclude, or null
   * @return matching row count
   */
  @Select("""
      SELECT COUNT(*) FROM department
      WHERE org_id = #{orgId} AND code = #{code}
        AND (#{excludeId} IS NULL OR id <> #{excludeId})
      """)
  long countCode(@Param("orgId") String orgId, @Param("code") String code, @Param("excludeId") String excludeId);

  /**
   * Inserts one department.
   *
   * @param id department id
   * @param orgId organization id
   * @param parentId parent id, or null
   * @param name display name
   * @param code optional code
   * @param sortOrder sibling order
   * @param status active state
   * @param now creation instant
   */
  @Insert("""
      INSERT INTO department
        (id, org_id, parent_id, name, code, sort_order, status, created_at, updated_at)
      VALUES
        (#{id}, #{orgId}, #{parentId}, #{name}, #{code}, #{sortOrder}, #{status}, #{now}, #{now})
      """)
  void insert(
      @Param("id") String id,
      @Param("orgId") String orgId,
      @Param("parentId") String parentId,
      @Param("name") String name,
      @Param("code") String code,
      @Param("sortOrder") int sortOrder,
      @Param("status") String status,
      @Param("now") Instant now);

  /**
   * Updates a department.
   *
   * @param orgId organization id
   * @param id department id
   * @param parentId parent id, or null for root
   * @param name display name
   * @param code optional code
   * @param sortOrder sibling order
   * @param status active state
   * @param now update instant
   * @return affected row count
   */
  @Update("""
      UPDATE department
      SET parent_id = #{parentId}, name = #{name}, code = #{code},
          sort_order = #{sortOrder}, status = #{status}, updated_at = #{now}
      WHERE org_id = #{orgId} AND id = #{id}
      """)
  int update(
      @Param("orgId") String orgId,
      @Param("id") String id,
      @Param("parentId") String parentId,
      @Param("name") String name,
      @Param("code") String code,
      @Param("sortOrder") int sortOrder,
      @Param("status") String status,
      @Param("now") Instant now);

  /**
   * Deletes one department.
   *
   * @param orgId organization id
   * @param id department id
   * @return affected row count
   */
  @Delete("DELETE FROM department WHERE org_id = #{orgId} AND id = #{id}")
  int delete(@Param("orgId") String orgId, @Param("id") String id);

  /**
   * Counts direct children.
   *
   * @param orgId organization id
   * @param id department id
   * @return child count
   */
  @Select("SELECT COUNT(*) FROM department WHERE org_id = #{orgId} AND parent_id = #{id}")
  long countChildren(@Param("orgId") String orgId, @Param("id") String id);

  /**
   * Counts non-deleted users directly assigned to a department.
   *
   * @param id department id
   * @return member count
   */
  @Select("SELECT COUNT(*) FROM app_user WHERE department_id = #{id} AND status <> 'DELETED'")
  long countMembers(@Param("id") String id);
}
