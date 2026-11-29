package com.deepersonal.deepersonal.server.directory.infrastructure;

import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** Reads roles for the admin directory. */
@Mapper
public interface RoleMapper {

  /**
   * Lists all roles ordered by code.
   *
   * @return role rows
   */
  @Select("SELECT id, org_id, code, name FROM app_role ORDER BY code")
  List<RoleRow> findRoles();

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
