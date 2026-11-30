package com.deepersonal.deepersonal.server.directory.application;

import com.deepersonal.deepersonal.server.directory.domain.DirectoryRepository;
import com.deepersonal.deepersonal.server.directory.domain.PagedResult;
import com.deepersonal.deepersonal.server.directory.domain.RoleSummary;
import com.deepersonal.deepersonal.server.directory.domain.UserSummary;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Directory read and write use cases for the admin console. */
@Service
public class DirectoryService {

  private static final int MAX_PAGE_SIZE = 100;
  private static final String DEFAULT_ROLE = "USER";

  private final DirectoryRepository repository;
  private final PasswordEncoder passwordEncoder;

  /**
   * Creates the service.
   *
   * @param repository directory repository
   * @param passwordEncoder password encoder
   */
  public DirectoryService(DirectoryRepository repository, PasswordEncoder passwordEncoder) {
    this.repository = repository;
    this.passwordEncoder = passwordEncoder;
  }

  /**
   * Lists users with optional search, status filter, and pagination.
   *
   * @param query optional search text
   * @param status optional exact status
   * @param page zero-based page index
   * @param size page size, clamped to 1..100
   * @return one page of users
   */
  public PagedResult<UserSummary> listUsers(String query, String status, int page, int size) {
    int safePage = Math.max(page, 0);
    int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    String normalizedQuery = normalize(query);
    String normalizedStatus = normalize(status);
    long total = repository.countUsers(normalizedQuery, normalizedStatus);
    List<UserSummary> items = repository.findUsers(
        normalizedQuery,
        normalizedStatus,
        safeSize,
        (long) safePage * safeSize);
    return new PagedResult<>(items, total, safePage, safeSize);
  }

  /**
   * Lists all roles.
   *
   * @return roles ordered by code
   */
  public List<RoleSummary> listRoles() {
    return repository.findRoles();
  }

  /**
   * Creates an active user and assigns roles.
   *
   * @param orgId organization id
   * @param login login name
   * @param displayName display name
   * @param password raw password
   * @param roleCodes requested role codes; empty assigns {@code USER}
   * @return the created user
   */
  @Transactional
  public UserSummary createUser(
      String orgId,
      String login,
      String displayName,
      String password,
      List<String> roleCodes) {
    String normalizedLogin = login.trim();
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
  public UserSummary updateStatus(String id, String status) {
    if (repository.updateStatus(id, status) == 0) {
      throw new UserNotFoundException();
    }
    return repository.findUserById(id);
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

  private static String normalize(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }
}
