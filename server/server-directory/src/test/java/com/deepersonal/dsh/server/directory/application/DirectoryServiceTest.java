package com.deepersonal.deepersonal.server.directory.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.deepersonal.deepersonal.server.directory.domain.DirectoryRepository;
import com.deepersonal.deepersonal.server.directory.domain.RoleSummary;
import com.deepersonal.deepersonal.server.directory.domain.UserSummary;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class DirectoryServiceTest {

  private final FakeRepository repository = new FakeRepository();
  private final PasswordEncoder encoder = new BCryptPasswordEncoder();
  private final DirectoryService service = new DirectoryService(repository, encoder);

  @Test
  void normalizesFiltersAndPaginates() {
    repository.users = List.of(new UserSummary(
        "u1", "o1", "alice", "Alice", "ACTIVE", Instant.parse("2026-11-29T00:00:00Z")));
    repository.total = 42;

    var result = service.listUsers(" alice ", " ACTIVE ", 2, 1000);

    assertEquals(2, result.page());
    assertEquals(100, result.size());
    assertEquals(42, result.total());
    assertEquals("alice", repository.query);
    assertEquals("ACTIVE", repository.status);
    assertEquals(100, repository.limit);
    assertEquals(200L, repository.offset);
    assertEquals("u1", result.items().get(0).id());
  }

  @Test
  void blankFiltersBecomeNull() {
    service.listUsers(" ", "", 0, 20);

    assertNull(repository.query);
    assertNull(repository.status);
  }

  @Test
  void listsRoles() {
    repository.roles = List.of(new RoleSummary("r1", "o1", "ADMIN", "Administrator"));

    assertEquals(1, service.listRoles().size());
    assertEquals("ADMIN", service.listRoles().get(0).code());
  }

  @Test
  void createsUserWithRoles() {
    UserSummary created = service.createUser(
        "o1", "bob", "Bob", "secret123", List.of("ADMIN"));

    assertNotNull(created);
    assertEquals("bob", created.login());
    assertEquals("ACTIVE", created.status());
    assertEquals(Set.of("ADMIN"), repository.assignedRoles);
  }

  @Test
  void rejectsDuplicateLogin() {
    repository.logins.add("bob");

    assertThrows(DuplicateLoginException.class,
        () -> service.createUser("o1", "bob", "Bob", "secret123", List.of("USER")));
  }

  @Test
  void rejectsUnknownRole() {
    assertThrows(InvalidRoleException.class,
        () -> service.createUser("o1", "bob", "Bob", "secret123", List.of("MISSING")));
  }

  @Test
  void updatesStatus() {
    repository.insertUser(
        "u1", "o1", "bob", "Bob", "hash", Instant.parse("2026-11-29T00:00:00Z"));

    UserSummary updated = service.updateStatus("u1", "DISABLED");

    assertEquals("DISABLED", updated.status());
  }

  @Test
  void rejectsUnknownUserStatus() {
    assertThrows(UserNotFoundException.class, () -> service.updateStatus("missing", "DISABLED"));
  }

  @Test
  void replacesUserRoles() {
    repository.insertUser(
        "u1", "o1", "bob", "Bob", "hash", Instant.parse("2026-11-29T00:00:00Z"));

    List<String> roles = service.updateUserRoles("u1", List.of("ADMIN", "USER"));

    assertEquals(List.of("ADMIN", "USER"), roles);
  }

  private static final class FakeRepository implements DirectoryRepository {

    private List<UserSummary> users = List.of();
    private List<RoleSummary> roles = List.of();
    private long total;
    private String query;
    private String status;
    private int limit;
    private long offset;
    private final Set<String> logins = new HashSet<>();
    private final Map<String, UserSummary> byId = new HashMap<>();
    private final Map<String, java.util.List<String>> rolesByUser = new HashMap<>();
    private final Set<String> roleCodes = Set.of("ADMIN", "USER");
    private final Set<String> assignedRoles = new HashSet<>();

    @Override
    public List<UserSummary> findUsers(String query, String status, int limit, long offset) {
      this.query = query;
      this.status = status;
      this.limit = limit;
      this.offset = offset;
      return users;
    }

    @Override
    public long countUsers(String query, String status) {
      return total;
    }

    @Override
    public List<RoleSummary> findRoles() {
      return roles;
    }

    @Override
    public UserSummary findUserById(String id) {
      return byId.get(id);
    }

    @Override
    public boolean existsByLogin(String orgId, String login) {
      return logins.contains(login);
    }

    @Override
    public void insertUser(
        String id,
        String orgId,
        String login,
        String displayName,
        String passwordHash,
        Instant createdAt) {
      logins.add(login);
      byId.put(id, new UserSummary(id, orgId, login, displayName, "ACTIVE", createdAt));
    }

    @Override
    public boolean roleExists(String orgId, String code) {
      return roleCodes.contains(code);
    }

    @Override
    public void assignRole(String userId, String orgId, String code) {
      assignedRoles.add(code);
      rolesByUser.computeIfAbsent(userId, key -> new java.util.ArrayList<>()).add(code);
    }

    @Override
    public java.util.List<String> findRoleCodes(String userId) {
      return rolesByUser.getOrDefault(userId, java.util.List.of());
    }

    @Override
    public void clearRoles(String userId) {
      rolesByUser.remove(userId);
    }

    @Override
    public int updateStatus(String id, String status) {
      UserSummary current = byId.get(id);
      if (current == null) {
        return 0;
      }
      byId.put(id, new UserSummary(
          current.id(),
          current.orgId(),
          current.login(),
          current.displayName(),
          status,
          current.createdAt()));
      return 1;
    }
  }
}
