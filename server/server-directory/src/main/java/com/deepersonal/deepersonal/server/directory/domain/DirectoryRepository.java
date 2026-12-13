package com.deepersonal.deepersonal.server.directory.domain;

import java.time.Instant;
import java.util.List;

/** Reads and writes directory rows for the admin console. */
public interface DirectoryRepository {

  /**
   * Finds users with optional login or display-name search and status filter.
   *
   * @param query optional search text
   * @param status optional exact status
   * @param departmentId optional direct department filter
   * @param limit page size
   * @param offset row offset
   * @return matching rows
   */
  List<UserSummary> findUsers(String query, String status, String departmentId, int limit, long offset);

  /**
   * Counts users with the same filters as {@link #findUsers}.
   *
   * @param query optional search text
   * @param status optional exact status
   * @param departmentId optional direct department filter
   * @return total matching rows
   */
  long countUsers(String query, String status, String departmentId);

  /**
   * Lists roles in one organization.
   *
   * @param orgId organization id
   * @return roles ordered by code
   */
  List<RoleSummary> findRoles(String orgId);

  /**
   * Finds one role.
   *
   * @param orgId organization id
   * @param id role id
   * @return the role, or {@code null}
   */
  RoleSummary findRoleById(String orgId, String id);

  /**
   * Counts users assigned to one role.
   *
   * @param roleId role id
   * @return assignment count
   */
  long countRoleAssignments(String roleId);

  /**
   * Inserts one role.
   *
   * @param id role id
   * @param orgId organization id
   * @param code role code
   * @param name display name
   * @param description description
   */
  void insertRole(String id, String orgId, String code, String name, String description);

  /**
   * Updates one role's display name and description.
   *
   * @param orgId organization id
   * @param id role id
   * @param name display name
   * @param description description
   * @return affected row count
   */
  int updateRole(String orgId, String id, String name, String description);

  /**
   * Deletes one unassigned role.
   *
   * @param orgId organization id
   * @param id role id
   * @return affected row count
   */
  int deleteRole(String orgId, String id);

  /**
   * Finds one user by id.
   *
   * @param id user id
   * @return the user, or {@code null}
   */
  UserSummary findUserById(String id);

  /**
   * Checks whether a login already exists in an organization.
   *
   * @param orgId organization id
   * @param login login name
   * @return true when the login exists
   */
  boolean existsByLogin(String orgId, String login);

  /**
   * Inserts one user.
   *
   * @param id user id
   * @param orgId organization id
   * @param login login name
   * @param displayName display name
   * @param passwordHash password hash
   * @param createdAt creation instant
   */
  void insertUser(
      String id,
      String orgId,
      String departmentId,
      String login,
      String displayName,
      String passwordHash,
      Instant createdAt);

  /**
   * Updates a non-deleted user's profile, department, and status.
   *
   * @param id user id
   * @param displayName display name
   * @param departmentId primary department
   * @param status ACTIVE or DISABLED
   * @return affected row count
   */
  int updateProfile(String id, String displayName, String departmentId, String status);

  /**
   * Soft-deletes a user.
   *
   * @param id user id
   * @param deletedAt deletion instant
   * @return affected row count
   */
  int softDelete(String id, Instant deletedAt);

  /**
   * Restores a soft-deleted user.
   *
   * @param id user id
   * @return affected row count
   */
  int restore(String id);

  /**
   * Counts active administrators in an organization.
   *
   * @param orgId organization id
   * @return active administrator count
   */
  long countActiveAdmins(String orgId);

  /**
   * Checks whether a role code exists in an organization.
   *
   * @param orgId organization id
   * @param code role code
   * @return true when the role exists
   */
  boolean roleExists(String orgId, String code);

  /**
   * Assigns one role to a user. Unknown roles are ignored.
   *
   * @param userId user id
   * @param orgId organization id
   * @param code role code
   */
  void assignRole(String userId, String orgId, String code);

  /**
   * Updates a user's status.
   *
   * @param id user id
   * @param status new status
   * @return affected row count
   */
  int updateStatus(String id, String status);

  /**
   * Replaces a user's password hash.
   *
   * @param id user id
   * @param passwordHash encoded password
   * @return rows updated
   */
  int updatePassword(String id, String passwordHash);

  /**
   * Lists role codes assigned to a user.
   *
   * @param userId user id
   * @return role codes ordered by code
   */
  List<String> findRoleCodes(String userId);

  /**
   * Removes every role assignment for a user.
   *
   * @param userId user id
   */
  void clearRoles(String userId);
}
