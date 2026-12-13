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
   * @param status optional exact status; deleted users are hidden unless requested
   * @param departmentId optional direct department filter
   * @param limit page size
   * @param offset row offset
   * @return matching rows
   */
  @Select("""
      SELECT id, org_id, department_id, login, display_name, status, deleted_at, created_at
      FROM app_user
      WHERE (#{query} IS NULL
             OR login LIKE CONCAT('%', #{query}, '%')
             OR display_name LIKE CONCAT('%', #{query}, '%'))
        AND ((#{status} IS NULL AND status <> 'DELETED') OR status = #{status})
        AND (#{departmentId} IS NULL OR department_id = #{departmentId})
      ORDER BY created_at DESC
      LIMIT #{limit} OFFSET #{offset}
      """)
  List<UserRow> findUsers(
      @Param("query") String query,
      @Param("status") String status,
      @Param("departmentId") String departmentId,
      @Param("limit") int limit,
      @Param("offset") long offset);

  /**
   * Counts users with the same filters as {@link #findUsers}.
   *
   * @param query optional search text
   * @param status optional exact status; deleted users are hidden unless requested
   * @param departmentId optional direct department filter
   * @return total matching rows
   */
  @Select("""
      SELECT COUNT(*)
      FROM app_user
      WHERE (#{query} IS NULL
             OR login LIKE CONCAT('%', #{query}, '%')
             OR display_name LIKE CONCAT('%', #{query}, '%'))
        AND ((#{status} IS NULL AND status <> 'DELETED') OR status = #{status})
        AND (#{departmentId} IS NULL OR department_id = #{departmentId})
      """)
  long countUsers(
      @Param("query") String query,
      @Param("status") String status,
      @Param("departmentId") String departmentId);

  /**
   * Finds one user by id.
   *
   * @param id user id
   * @return the row, or {@code null}
   */
  @Select("""
      SELECT id, org_id, department_id, login, display_name, status, deleted_at, created_at
      FROM app_user
      WHERE id = #{id}
      """)
  UserRow findById(@Param("id") String id);

  /**
   * Counts users with a login in one organization, including deleted users.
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
   * @param departmentId primary department id
   * @param login login name
   * @param displayName display name
   * @param passwordHash password hash
   * @param createdAt creation instant
   */
  @Insert("""
      INSERT INTO app_user
        (id, org_id, department_id, login, display_name, status, password_hash, created_at)
      VALUES
        (#{id}, #{orgId}, #{departmentId}, #{login}, #{displayName}, 'ACTIVE', #{passwordHash}, #{createdAt})
      """)
  void insertUser(
      @Param("id") String id,
      @Param("orgId") String orgId,
      @Param("departmentId") String departmentId,
      @Param("login") String login,
      @Param("displayName") String displayName,
      @Param("passwordHash") String passwordHash,
      @Param("createdAt") Instant createdAt);

  /**
   * Updates editable profile fields.
   *
   * @param id user id
   * @param displayName display name
   * @param departmentId primary department
   * @param status ACTIVE or DISABLED
   * @return affected row count
   */
  @Update("""
      UPDATE app_user
      SET display_name = #{displayName}, department_id = #{departmentId}, status = #{status}
      WHERE id = #{id} AND status <> 'DELETED'
      """)
  int updateProfile(
      @Param("id") String id,
      @Param("displayName") String displayName,
      @Param("departmentId") String departmentId,
      @Param("status") String status);

  /**
   * Updates a user's non-deleted status.
   *
   * @param id user id
   * @param status new status
   * @return affected row count
   */
  @Update("UPDATE app_user SET status = #{status} WHERE id = #{id} AND status <> 'DELETED'")
  int updateStatus(@Param("id") String id, @Param("status") String status);

  /**
   * Replaces a user's password hash.
   *
   * @param id user id
   * @param passwordHash encoded password
   * @return affected row count
   */
  @Update("UPDATE app_user SET password_hash = #{passwordHash} WHERE id = #{id} AND status <> 'DELETED'")
  int updatePassword(@Param("id") String id, @Param("passwordHash") String passwordHash);

  /**
   * Soft-deletes a user.
   *
   * @param id user id
   * @param now deletion instant
   * @return affected row count
   */
  @Update("UPDATE app_user SET status = 'DELETED', deleted_at = #{now} WHERE id = #{id} AND status <> 'DELETED'")
  int softDelete(@Param("id") String id, @Param("now") Instant now);

  /**
   * Restores a soft-deleted user to active.
   *
   * @param id user id
   * @return affected row count
   */
  @Update("UPDATE app_user SET status = 'ACTIVE', deleted_at = NULL WHERE id = #{id} AND status = 'DELETED'")
  int restore(@Param("id") String id);

  /**
   * Counts active users with the admin role in an organization.
   *
   * @param orgId organization id
   * @return active administrator count
   */
  @Select("""
      SELECT COUNT(DISTINCT u.id)
      FROM app_user u
      JOIN app_user_role ur ON ur.user_id = u.id
      JOIN app_role r ON r.id = ur.role_id
      WHERE u.org_id = #{orgId} AND u.status = 'ACTIVE' AND r.code = 'ADMIN'
      """)
  long countActiveAdmins(@Param("orgId") String orgId);
}
