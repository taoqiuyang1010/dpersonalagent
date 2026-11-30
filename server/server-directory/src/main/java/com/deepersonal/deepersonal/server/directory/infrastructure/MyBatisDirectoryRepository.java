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
  public List<UserSummary> findUsers(String query, String status, int limit, long offset) {
    return users.findUsers(query, status, limit, offset).stream()
        .map(MyBatisDirectoryRepository::toUser)
        .toList();
  }

  @Override
  public long countUsers(String query, String status) {
    return users.countUsers(query, status);
  }

  @Override
  public List<RoleSummary> findRoles() {
    return roles.findRoles().stream()
        .map(row -> new RoleSummary(row.getId(), row.getOrgId(), row.getCode(), row.getName()))
        .toList();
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
      String login,
      String displayName,
      String passwordHash,
      Instant createdAt) {
    users.insertUser(id, orgId, login, displayName, passwordHash, createdAt);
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
  public List<String> findRoleCodes(String userId) {
    return userRoles.findRoleCodes(userId);
  }

  @Override
  public void clearRoles(String userId) {
    userRoles.clearRoles(userId);
  }

  private static UserSummary toUser(UserRow row) {
    return new UserSummary(
        row.getId(),
        row.getOrgId(),
        row.getLogin(),
        row.getDisplayName(),
        row.getStatus(),
        row.getCreatedAt());
  }
}
