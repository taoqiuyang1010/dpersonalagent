package com.deepersonal.deepersonal.server.identity.infrastructure;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** Reads role codes assigned to a user. */
@Mapper
public interface UserRoleMapper {

  /**
   * Lists role codes for one user.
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
}
