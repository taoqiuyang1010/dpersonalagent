package com.deepersonal.deepersonal.server.app.local;

import com.deepersonal.deepersonal.server.identity.domain.UserAccount;
import com.deepersonal.deepersonal.server.identity.domain.UserAccountRepository;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Seeds local-only organizations, roles, and the development administrator. */
@Configuration
@Profile("local")
public class LocalSeedConfiguration {

  private static final Logger LOG = LoggerFactory.getLogger(LocalSeedConfiguration.class);
  private static final String LOCAL_ORG_ID = "00000000-0000-0000-0000-000000000001";
  private static final String ADMIN_ROLE_ID = "00000000-0000-0000-0000-000000000101";
  private static final String USER_ROLE_ID = "00000000-0000-0000-0000-000000000102";

  /**
   * Ensures the local organization, roles, and {@code admin/admin123} account exist.
   *
   * @param users user repository
   * @param passwordEncoder password encoder
   * @param jdbc JDBC template
   * @return seeding runner
   */
  @Bean
  public CommandLineRunner seedLocalAdmin(
      UserAccountRepository users,
      PasswordEncoder passwordEncoder,
      JdbcTemplate jdbc) {
    return args -> {
      Instant now = Instant.now();
      jdbc.update(
          "INSERT IGNORE INTO org (id, name, status, created_at) VALUES (?, ?, ?, ?)",
          LOCAL_ORG_ID,
          "Local",
          "ACTIVE",
          Timestamp.from(now));
      jdbc.update(
          "INSERT IGNORE INTO app_role (id, org_id, code, name) VALUES (?, ?, ?, ?)",
          ADMIN_ROLE_ID,
          LOCAL_ORG_ID,
          "ADMIN",
          "Administrator");
      jdbc.update(
          "INSERT IGNORE INTO app_role (id, org_id, code, name) VALUES (?, ?, ?, ?)",
          USER_ROLE_ID,
          LOCAL_ORG_ID,
          "USER",
          "User");

      UserAccount existing = users.findByLogin("admin").orElse(null);
      String adminId;
      if (existing == null) {
        adminId = UUID.randomUUID().toString();
        jdbc.update(
            "INSERT INTO app_user (id, org_id, login, display_name, status, password_hash, created_at)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?)",
            adminId,
            LOCAL_ORG_ID,
            "admin",
            "Local Admin",
            "ACTIVE",
            passwordEncoder.encode("admin123"),
            Timestamp.from(now));
        LOG.warn("Seeded local admin user 'admin' with the development password; local profile only");
      } else {
        adminId = existing.id();
      }

      jdbc.update(
          "INSERT IGNORE INTO app_user_role (user_id, role_id)"
              + " SELECT ?, id FROM app_role WHERE org_id = ? AND code = 'ADMIN'",
          adminId,
          LOCAL_ORG_ID);
    };
  }
}
