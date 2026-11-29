package com.deepersonal.deepersonal.server.directory.infrastructure;

import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** Reads and replaces role assignments for one user. */
@Mapper
public interface DirectoryUserRoleMapper {

  /**
   * Lists role codes assigned to a user.
   *
   * @param userId user id
   * @return role codes ordered by code
   */
  @Select("""
      SELECT r.code
      FROM app_role r
      JOIN app_user_role ur ON ur.role_id = r.id
      WHERE ur.user_id = #{userId}
      ORDER BY r.code
      """)
  List<String> findRoleCodes(@Param("userId") String userId);

  /**
   * Removes every role assignment for a user.
   *
   * @param userId user id
   * @return affected row count
   */
  @Delete("DELETE FROM app_user_role WHERE user_id = #{userId}")
  int clearRoles(@Param("userId") String userId);
}
