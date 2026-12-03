package com.deepersonal.deepersonal.server.directory.infrastructure;

import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** Reads and writes roles for the admin directory. */
@Mapper
public interface RoleMapper {

  /**
   * Lists roles in one organization with assignment counts.
   *
   * @param orgId organization id
   * @return role rows ordered by code
   */
  @Select("""
      SELECT r.id, r.org_id, r.code, r.name, r.description,
             (SELECT COUNT(*) FROM app_user_role ur WHERE ur.role_id = r.id) AS user_count
      FROM app_role r
      WHERE r.org_id = #{orgId}
      ORDER BY r.code
      """)
  List<RoleRow> findRoles(@Param("orgId") String orgId);

  /**
   * Finds one role in an organization.
   *
   * @param orgId organization id
   * @param id role id
   * @return role row, or {@code null}
   */
  @Select("""
      SELECT r.id, r.org_id, r.code, r.name, r.description,
             (SELECT COUNT(*) FROM app_user_role ur WHERE ur.role_id = r.id) AS user_count
      FROM app_role r
      WHERE r.org_id = #{orgId} AND r.id = #{id}
      """)
  RoleRow findById(@Param("orgId") String orgId, @Param("id") String id);

  /**
   * Counts a role code in one organization.
   *
   * @param orgId organization id
   * @param code role code
   * @return matching row count
   */
  @Select("SELECT COUNT(*) FROM app_role WHERE org_id = #{orgId} AND code = #{code}")
  long countRole(@Param("orgId") String orgId, @Param("code") String code);

  /**
   * Counts users assigned to a role.
   *
   * @param roleId role id
   * @return assignment count
   */
  @Select("SELECT COUNT(*) FROM app_user_role WHERE role_id = #{roleId}")
  long countAssignments(@Param("roleId") String roleId);

  /**
   * Inserts one role.
   *
   * @param row role row
   */
  @Insert("""
      INSERT INTO app_role (id, org_id, code, name, description)
      VALUES (#{id}, #{orgId}, #{code}, #{name}, #{description})
      """)
  void insert(RoleRow row);

  /**
   * Updates a role's display name and description.
   *
   * @param orgId organization id
   * @param id role id
   * @param name display name
   * @param description description
   * @return affected row count
   */
  @Update("""
      UPDATE app_role SET name = #{name}, description = #{description}
      WHERE org_id = #{orgId} AND id = #{id}
      """)
  int update(
      @Param("orgId") String orgId,
      @Param("id") String id,
      @Param("name") String name,
      @Param("description") String description);

  /**
   * Deletes one unassigned role.
   *
   * @param orgId organization id
   * @param id role id
   * @return affected row count
   */
  @Delete("DELETE FROM app_role WHERE org_id = #{orgId} AND id = #{id}")
  int delete(@Param("orgId") String orgId, @Param("id") String id);

  /**
   * Assigns one role to a user.
   *
   * @param userId user id
   * @param orgId organization id
   * @param code role code
   */
  @Insert("""
      INSERT IGNORE INTO app_user_role (user_id, role_id)
      SELECT #{userId}, id FROM app_role
      WHERE org_id = #{orgId} AND code = #{code}
      """)
  void assignRole(
      @Param("userId") String userId,
      @Param("orgId") String orgId,
      @Param("code") String code);
}
