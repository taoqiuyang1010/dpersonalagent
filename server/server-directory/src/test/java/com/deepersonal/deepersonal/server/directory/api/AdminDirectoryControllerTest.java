package com.deepersonal.deepersonal.server.directory.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deepersonal.deepersonal.server.directory.application.DirectoryService;
import com.deepersonal.deepersonal.server.directory.domain.DirectoryRepository;
import com.deepersonal.deepersonal.server.directory.domain.RoleSummary;
import com.deepersonal.deepersonal.server.directory.domain.UserSummary;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AdminDirectoryControllerTest {

  private final DirectoryRepository repository = new DirectoryRepository() {
    @Override
    public List<UserSummary> findUsers(String query, String status, int limit, long offset) {
      return List.of(new UserSummary(
          "u1", "o1", "alice", "Alice", "ACTIVE", Instant.parse("2026-11-29T00:00:00Z")));
    }

    @Override
    public long countUsers(String query, String status) {
      return 1;
    }

    @Override
    public List<RoleSummary> findRoles() {
      return List.of(new RoleSummary("r1", "o1", "ADMIN", "Administrator"));
    }

    @Override
    public UserSummary findUserById(String id) {
      return null;
    }

    @Override
    public boolean existsByLogin(String orgId, String login) {
      return false;
    }

    @Override
    public void insertUser(
        String id,
        String orgId,
        String login,
        String displayName,
        String passwordHash,
        Instant createdAt) {
      throw new UnsupportedOperationException();
    }

    @Override
    public boolean roleExists(String orgId, String code) {
      return true;
    }

    @Override
    public void assignRole(String userId, String orgId, String code) {
      throw new UnsupportedOperationException();
    }

    @Override
    public int updateStatus(String id, String status) {
      return 0;
    }

    @Override
    public List<String> findRoleCodes(String userId) {
      return List.of();
    }

    @Override
    public void clearRoles(String userId) {
    }
  };

  private final MockMvc mockMvc = MockMvcBuilders
      .standaloneSetup(new AdminDirectoryController(
          new DirectoryService(repository, new BCryptPasswordEncoder())))
      .build();

  @Test
  void listsUsers() throws Exception {
    mockMvc.perform(get("/api/admin/v1/users")
            .param("page", "0")
            .param("size", "20"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.items[0].login").value("alice"));
  }

  @Test
  void listsRoles() throws Exception {
    mockMvc.perform(get("/api/admin/v1/roles"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].code").value("ADMIN"));
  }
}
