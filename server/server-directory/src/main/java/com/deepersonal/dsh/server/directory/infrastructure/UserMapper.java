package com.deepersonal.deepersonal.server.directory.infrastructure;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** Reads users for the admin directory. */
@Mapper
public interface UserMapper {

  /**
   * Finds one page of users.
   *
   * @param query optional search text
   * @param status optional exact status
   * @param limit page size
   * @param offset row offset
   * @return matching rows
   */
  @Select("""
      SELECT id, org_id, login, display_name, status, created_at
      FROM app_user
      WHERE (#{query} IS NULL
             OR login LIKE CONCAT('%', #{query}, '%')
             OR display_name LIKE CONCAT('%', #{query}, '%'))
        AND (#{status} IS NULL OR status = #{status})
      ORDER BY created_at DESC
      LIMIT #{limit} OFFSET #{offset}
      """)
  List<UserRow> findUsers(
      @Param("query") String query,
      @Param("status") String status,
      @Param("limit") int limit,
      @Param("offset") long offset);

  /**
   * Counts users with the same filters as {@link #findUsers}.
   *
   * @param query optional search text
   * @param status optional exact status
   * @return total matching rows
   */
  @Select("""
      SELECT COUNT(*)
      FROM app_user
      WHERE (#{query} IS NULL
             OR login LIKE CONCAT('%', #{query}, '%')
             OR display_name LIKE CONCAT('%', #{query}, '%'))
        AND (#{status} IS NULL OR status = #{status})
      """)
  long countUsers(@Param("query") String query, @Param("status") String status);

  /**
   * Finds one user by id.
   *
   * @param id user id
   * @return the row, or {@code null}
   */
  @Select("""
      SELECT id, org_id, login, display_name, status, created_at
      FROM app_user
      WHERE id = #{id}
      """)
  UserRow findById(@Param("id") String id);

  /**
   * Counts users with a login in one organization.
   *
   * @param orgId organization id
   * @param login login name
   * @return matching row count
   */
  @Select("SELECT COUNT(*) FROM app_user WHERE org_id = #{orgId} AND login = #{login}")
  long countByLogin(@Param("orgId") String orgId, @Param("login") String login);

  /**
   * Inserts one active user.
   *
   * @param id user id
   * @param orgId organization id
   * @param login login name
   * @param displayName display name
   * @param passwordHash password hash
   * @param createdAt creation instant
   */
  @Insert("""
      INSERT INTO app_user
        (id, org_id, login, display_name, status, password_hash, created_at)
      VALUES
        (#{id}, #{orgId}, #{login}, #{displayName}, 'ACTIVE', #{passwordHash}, #{createdAt})
      """)
  void insertUser(
      @Param("id") String id,
      @Param("orgId") String orgId,
      @Param("login") String login,
      @Param("displayName") String displayName,
      @Param("passwordHash") String passwordHash,
      @Param("createdAt") Instant createdAt);

  /**
   * Updates a user's status.
   *
   * @param id user id
   * @param status new status
   * @return affected row count
   */
  @Update("UPDATE app_user SET status = #{status} WHERE id = #{id}")
  int updateStatus(@Param("id") String id, @Param("status") String status);
}
