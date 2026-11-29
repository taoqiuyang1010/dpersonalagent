package com.deepersonal.deepersonal.server.identity.infrastructure;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** Reads authentication rows from {@code app_user}. */
@Mapper
public interface UserAccountMapper {

  /**
   * Finds a user by login name.
   *
   * @param login login name
   * @return the row, or {@code null}
   */
  @Select("""
      SELECT id, org_id, login, display_name, status, password_hash
      FROM app_user
      WHERE login = #{login}
      """)
  UserAccountRow findByLogin(@Param("login") String login);

  /**
   * Finds a user by id.
   *
   * @param id user id
   * @return the row, or {@code null}
   */
  @Select("""
      SELECT id, org_id, login, display_name, status, password_hash
      FROM app_user
      WHERE id = #{id}
      """)
  UserAccountRow findById(@Param("id") String id);
}
