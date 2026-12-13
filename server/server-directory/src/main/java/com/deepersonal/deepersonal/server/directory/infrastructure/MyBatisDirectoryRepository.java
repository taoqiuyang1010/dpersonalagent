package com.deepersonal.deepersonal.server.directory.infrastructure;

import com.deepersonal.deepersonal.server.directory.domain.DirectoryRepository;
import com.deepersonal.deepersonal.server.directory.domain.RoleSummary;
import com.deepersonal.deepersonal.server.directory.domain.UserSummary;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Repository;

/** MyBatis-backed directory queries. */
@Repository
public class MyBatisDirectoryRepository implements DirectoryRepository {

  private final UserMapper users;
  private final RoleMapper roles;
  private final DirectoryUserRoleMapper userRoles;

  /**
   * Creates the repository.
   *
   * @param users user mapper
   * @param roles role mapper
   * @param userRoles user-role mapper
   */
  public MyBatisDirectoryRepository(UserMapper users, RoleMapper roles, DirectoryUserRoleMapper userRoles) {
    this.users = users;
    this.roles = roles;
    this.userRoles = userRoles;
  }

  @Override
  public List<UserSummary> findUsers(String query, String status, String departmentId, int limit, long offset) {
    return users.findUsers(query, status, departmentId, limit, offset).stream()
        .map(MyBatisDirectoryRepository::toUser)
        .toList();
  }

  @Override
  public long countUsers(String query, String status, String departmentId) {
    return users.countUsers(query, status, departmentId);
  }

  @Override
  public List<RoleSummary> findRoles(String orgId) {
    return roles.findRoles(orgId).stream().map(MyBatisDirectoryRepository::toRole).toList();
  }

  @Override
  public RoleSummary findRoleById(String orgId, String id) {
    RoleRow row = roles.findById(orgId, id);
    return row == null ? null : toRole(row);
  }

  @Override
  public long countRoleAssignments(String roleId) {
    return roles.countAssignments(roleId);
  }

  @Override
  public void insertRole(String id, String orgId, String code, String name, String description) {
    RoleRow row = new RoleRow();
    row.setId(id);
    row.setOrgId(orgId);
    row.setCode(code);
    row.setName(name);
    row.setDescription(description);
    roles.insert(row);
  }

  @Override
  public int updateRole(String orgId, String id, String name, String description) {
    return roles.update(orgId, id, name, description);
  }

  @Override
  public int deleteRole(String orgId, String id) {
    return roles.delete(orgId, id);
  }

  @Override
  public UserSummary findUserById(String id) {
    UserRow row = users.findById(id);
    return row == null ? null : toUser(row);
  }

  @Override
  public boolean existsByLogin(String orgId, String login) {
    return users.countByLogin(orgId, login) > 0;
  }

  @Override
  public void insertUser(
      String id,
      String orgId,
      String departmentId,
      String login,
      String displayName,
      String passwordHash,
      Instant createdAt) {
    users.insertUser(id, orgId, departmentId, login, displayName, passwordHash, createdAt);
  }

  @Override
  public int updateProfile(String id, String displayName, String departmentId, String status) {
    return users.updateProfile(id, displayName, departmentId, status);
  }

  @Override
  public int softDelete(String id, Instant deletedAt) {
    return users.softDelete(id, deletedAt);
  }

  @Override
  public int restore(String id) {
    return users.restore(id);
  }

  @Override
  public long countActiveAdmins(String orgId) {
    return users.countActiveAdmins(orgId);
  }

  @Override
  public boolean roleExists(String orgId, String code) {
    return roles.countRole(orgId, code) > 0;
  }

  @Override
  public void assignRole(String userId, String orgId, String code) {
    roles.assignRole(userId, orgId, code);
  }

  @Override
  public int updateStatus(String id, String status) {
    return users.updateStatus(id, status);
  }

  @Override
  public int updatePassword(String id, String passwordHash) {
    return users.updatePassword(id, passwordHash);
  }

  @Override
  public List<String> findRoleCodes(String userId) {
    return userRoles.findRoleCodes(userId);
  }

  @Override
  public void clearRoles(String userId) {
    userRoles.clearRoles(userId);
  }

  private static RoleSummary toRole(RoleRow row) {
    boolean builtIn = "ADMIN".equals(row.getCode()) || "USER".equals(row.getCode());
    return new RoleSummary(
        row.getId(), row.getOrgId(), row.getCode(), row.getName(), row.getDescription(),
        builtIn, row.getUserCount() == null ? 0 : row.getUserCount());
  }

  private static UserSummary toUser(UserRow row) {
    return new UserSummary(
        row.getId(),
        row.getOrgId(),
        row.getDepartmentId(),
        row.getLogin(),
        row.getDisplayName(),
        row.getStatus(),
        row.getCreatedAt());
  }
}
