package com.deepersonal.deepersonal.server.directory.application;

import com.deepersonal.deepersonal.server.directory.infrastructure.DepartmentMapper;
import com.deepersonal.deepersonal.server.directory.infrastructure.DepartmentRow;
import com.deepersonal.deepersonal.server.directory.domain.DirectoryRepository;
import com.deepersonal.deepersonal.server.directory.domain.PagedResult;
import com.deepersonal.deepersonal.server.directory.domain.RoleSummary;
import com.deepersonal.deepersonal.server.directory.domain.UserSummary;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Directory read and write use cases for the admin console. */
@Service
public class DirectoryService {

  private static final int MAX_PAGE_SIZE = 100;
  private static final String DEFAULT_ROLE = "USER";

  private final DirectoryRepository repository;
  private final DepartmentMapper departments;
  private final PasswordEncoder passwordEncoder;

  /**
   * Creates the service.
   *
   * @param repository directory repository
   * @param departments department mapper for assignment validation
   * @param passwordEncoder password encoder
   */
  public DirectoryService(DirectoryRepository repository, DepartmentMapper departments, PasswordEncoder passwordEncoder) {
    this.repository = repository;
    this.departments = departments;
    this.passwordEncoder = passwordEncoder;
  }

  /**
   * Lists users with optional search, status filter, and pagination.
   *
   * @param query optional search text
   * @param status optional exact status
   * @param departmentId optional direct department filter
   * @param page zero-based page index
   * @param size page size, clamped to 1..100
   * @return one page of users
   */
  public PagedResult<UserSummary> listUsers(String query, String status, String departmentId, int page, int size) {
    int safePage = Math.max(page, 0);
    int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    String normalizedQuery = normalize(query);
    String normalizedStatus = normalize(status);
    String normalizedDepartment = normalize(departmentId);
    long total = repository.countUsers(normalizedQuery, normalizedStatus, normalizedDepartment);
    List<UserSummary> items = repository.findUsers(
        normalizedQuery,
        normalizedStatus,
        normalizedDepartment,
        safeSize,
        (long) safePage * safeSize);
    return new PagedResult<>(items, total, safePage, safeSize);
  }

  /**
   * Lists all roles in one organization.
   *
   * @param orgId organization id
   * @return roles ordered by code
   */
  public List<RoleSummary> listRoles(String orgId) {
    return repository.findRoles(orgId);
  }

  /**
   * Creates a custom role.
   *
   * @param orgId organization id
   * @param code stable role code
   * @param name display name
   * @param description optional description
   * @return the created role
   */
  @Transactional
  public RoleSummary createRole(String orgId, String code, String name, String description) {
    String normalizedCode = code == null ? "" : code.trim().toUpperCase();
    if (!normalizedCode.matches("[A-Z][A-Z0-9_]{1,63}")) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "角色编码需以字母开头，只含大写字母、数字和下划线");
    }
    String normalizedName = requireRoleName(name);
    if (repository.roleExists(orgId, normalizedCode)) {
      throw conflict("角色编码已存在");
    }
    String id = UUID.randomUUID().toString();
    repository.insertRole(id, orgId, normalizedCode, normalizedName, normalizeDescription(description));
    return repository.findRoleById(orgId, id);
  }

  /**
   * Updates a role's display name and description; the code is immutable.
   *
   * @param orgId organization id
   * @param id role id
   * @param name display name
   * @param description optional description
   * @return the updated role
   */
  @Transactional
  public RoleSummary updateRole(String orgId, String id, String name, String description) {
    RoleSummary current = requireRole(orgId, id);
    String normalizedName = requireRoleName(name);
    repository.updateRole(orgId, current.id(), normalizedName, normalizeDescription(description));
    return repository.findRoleById(orgId, id);
  }

  /**
   * Deletes an unassigned custom role.
   *
   * @param orgId organization id
   * @param id role id
   */
  @Transactional
  public void deleteRole(String orgId, String id) {
    RoleSummary current = requireRole(orgId, id);
    if (current.builtIn()) throw conflict("内置角色不能删除");
    if (repository.countRoleAssignments(id) > 0) throw conflict("该角色仍有成员，请先移除成员");
    repository.deleteRole(orgId, id);
  }

  private RoleSummary requireRole(String orgId, String id) {
    RoleSummary role = repository.findRoleById(orgId, id);
    if (role == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "角色不存在");
    return role;
  }

  private static String requireRoleName(String name) {
    String normalized = name == null ? "" : name.trim();
    if (normalized.length() < 2 || normalized.length() > 100) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "角色名称需为 2-100 个字符");
    }
    return normalized;
  }

  private static String normalizeDescription(String description) {
    if (description == null) return "";
    String normalized = description.trim();
    if (normalized.length() > 500) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "角色说明不能超过 500 个字符");
    return normalized;
  }

  /**
   * Creates an active user and assigns roles.
   *
   * @param orgId organization id
   * @param departmentId primary department id
   * @param login login name
   * @param displayName display name
   * @param password raw password
   * @param roleCodes requested role codes; empty assigns {@code USER}
   * @return the created user
   */
  @Transactional
  public UserSummary createUser(
      String orgId,
      String departmentId,
      String login,
      String displayName,
      String password,
      List<String> roleCodes) {
    String normalizedLogin = login.trim();
    requireAssignableDepartment(orgId, departmentId);
    if (repository.existsByLogin(orgId, normalizedLogin)) {
      throw new DuplicateLoginException();
    }
    List<String> codes = roleCodes == null || roleCodes.isEmpty()
        ? List.of(DEFAULT_ROLE)
        : roleCodes.stream().map(String::trim).distinct().toList();
    for (String code : codes) {
      if (!repository.roleExists(orgId, code)) {
        throw new InvalidRoleException(code);
      }
    }

    String id = UUID.randomUUID().toString();
    Instant now = Instant.now();
    repository.insertUser(
        id,
        orgId,
        departmentId,
        normalizedLogin,
        displayName.trim(),
        passwordEncoder.encode(password),
        now);
    for (String code : codes) {
      repository.assignRole(id, orgId, code);
    }
    return repository.findUserById(id);
  }

  /**
   * Updates a user's status.
   *
   * @param id user id
   * @param status new status
   * @return the updated user
   */
  @Transactional
  /**
   * Resets a user's password; an administrator sets the new value.
   *
   * @param orgId organization id
   * @param id user id
   * @param newPassword the replacement password
   * @return the updated user
   */
  public UserSummary resetPassword(String orgId, String id, String newPassword) {
    UserSummary current = requireUser(id);
    if ("DELETED".equals(current.status())) throw conflict("已删除用户不能重置密码");
    if (newPassword == null || newPassword.length() < 8) throw conflict("密码至少 8 位");
    if (repository.updatePassword(id, passwordEncoder.encode(newPassword)) == 0) {
      throw new UserNotFoundException();
    }
    return repository.findUserById(id);
  }
  public UserSummary updateStatus(String id, String status) {
    String normalized = normalizeStatus(status);
    UserSummary current = requireUser(id);
    if ("DELETED".equals(current.status())) throw conflict("已删除用户请使用恢复操作");
    if (repository.updateStatus(id, normalized) == 0) {
      throw new UserNotFoundException();
    }
    return repository.findUserById(id);
  }

  /**
   * Updates a user's display name, department, and active state.
   *
   * @param id user id
   * @param displayName display name
   * @param departmentId primary department id
   * @param status ACTIVE or DISABLED
   * @return updated user
   */
  @Transactional
  public UserSummary updateUser(String orgId, String id, String displayName, String departmentId, String status) {
    UserSummary current = requireUserInOrg(orgId, id);
    if ("DELETED".equals(current.status())) throw conflict("已删除用户请先恢复再修改");
    String normalizedName = displayName == null ? "" : displayName.trim();
    if (normalizedName.length() < 2 || normalizedName.length() > 100) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "显示名称需要 2-100 个字符");
    }
    requireAssignableDepartment(current.orgId(), departmentId);
    String normalizedStatus = normalizeStatus(status);
    if (repository.updateProfile(id, normalizedName, departmentId, normalizedStatus) == 0) {
      throw new UserNotFoundException();
    }
    return repository.findUserById(id);
  }

  /**
   * Soft-deletes a user while preserving history.
   *
   * @param orgId administrator organization id
   * @param id user id
   * @param actorId signed-in administrator id
   */
  @Transactional
  public void deleteUser(String orgId, String id, String actorId) {
    UserSummary current = requireUserInOrg(orgId, id);
    if (id.equals(actorId)) throw conflict("不能删除当前登录用户");
    if ("DELETED".equals(current.status())) return;
    if (repository.findRoleCodes(id).contains("ADMIN") && repository.countActiveAdmins(current.orgId()) <= 1) {
      throw conflict("不能删除最后一个可用的管理员");
    }
    repository.softDelete(id, Instant.now());
  }

  /**
   * Restores a soft-deleted user to active state.
   *
   * @param orgId administrator organization id
   * @param id user id
   * @return restored user
   */
  @Transactional
  public UserSummary restoreUser(String orgId, String id) {
    UserSummary current = requireUserInOrg(orgId, id);
    if (!"DELETED".equals(current.status())) throw conflict("只有已删除用户可以恢复");
    repository.restore(id);
    return repository.findUserById(id);
  }

  private void requireAssignableDepartment(String orgId, String departmentId) {
    if (departmentId == null || departmentId.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择所属部门");
    }
    DepartmentRow department = departments.findById(orgId, departmentId);
    if (department == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "所属部门不存在");
    }
    if (!"ACTIVE".equals(department.getStatus())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能分配到已停用的部门");
    }
  }

  private static String normalizeStatus(String status) {
    String normalized = status == null ? "" : status.trim().toUpperCase();
    if (!"ACTIVE".equals(normalized) && !"DISABLED".equals(normalized) && !"SUSPENDED".equals(normalized)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "用户状态必须是 ACTIVE、DISABLED 或 SUSPENDED");
    }
    return normalized;
  }

  private static ResponseStatusException conflict(String message) {
    return new ResponseStatusException(HttpStatus.CONFLICT, message);
  }

  /**
   * Lists a user's role codes.
   *
   * @param id user id
   * @return role codes ordered by code
   */
  public List<String> userRoles(String id) {
    requireUser(id);
    return repository.findRoleCodes(id);
  }

  /**
   * Replaces a user's role assignment.
   *
   * @param id user id
   * @param roleCodes complete next role set
   * @return assigned role codes ordered by code
   */
  @Transactional
  public List<String> updateUserRoles(String id, List<String> roleCodes) {
    UserSummary user = requireUser(id);
    List<String> codes = roleCodes == null
        ? List.of()
        : roleCodes.stream().map(String::trim).distinct().toList();
    for (String code : codes) {
      if (!repository.roleExists(user.orgId(), code)) {
        throw new InvalidRoleException(code);
      }
    }
    repository.clearRoles(id);
    for (String code : codes) {
      repository.assignRole(id, user.orgId(), code);
    }
    return repository.findRoleCodes(id);
  }

  private UserSummary requireUser(String id) {
    UserSummary user = repository.findUserById(id);
    if (user == null) {
      throw new UserNotFoundException();
    }
    return user;
  }

  private UserSummary requireUserInOrg(String orgId, String id) {
    UserSummary user = repository.findUserById(id);
    if (user == null || !orgId.equals(user.orgId())) {
      throw new UserNotFoundException();
    }
    return user;
  }

  private static String normalize(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }
}
