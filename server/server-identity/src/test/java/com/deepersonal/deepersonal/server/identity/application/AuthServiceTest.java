package com.deepersonal.deepersonal.server.identity.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.deepersonal.deepersonal.server.identity.domain.RefreshToken;
import com.deepersonal.deepersonal.server.identity.domain.RefreshTokenRepository;
import com.deepersonal.deepersonal.server.identity.domain.UserAccount;
import com.deepersonal.deepersonal.server.identity.domain.UserAccountRepository;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTest {

  private final InMemoryUsers users = new InMemoryUsers();
  private final InMemoryRefreshTokens refreshTokens = new InMemoryRefreshTokens();
  private final PasswordEncoder encoder = new BCryptPasswordEncoder();
  private AuthService service;

  @BeforeEach
  void setUp() {
    IdentityProperties properties = new IdentityProperties();
    properties.setSecret("01234567890123456789012345678901");
    properties.setIssuer("deepersonal-test");
    UserAccount user = new UserAccount(
        "u1", "o1", "alice", "Alice", "ACTIVE", encoder.encode("secret"));
    users.byLogin.put("alice", user);
    users.byId.put("u1", user);
    service = new AuthService(users, refreshTokens, encoder, new JwtTokenService(properties), properties);
  }

  @Test
  void loginIssuesAccessAndRefreshTokens() {
    TokenPair pair = service.login("alice", "secret", "laptop");

    assertEquals("Bearer", pair.tokenType());
    assertTrue(pair.expiresIn() > 0);
    assertEquals("u1", new JwtTokenService(properties()).decode(pair.accessToken()).getSubject());
    assertTrue(refreshTokens.active(pair.refreshToken()));
  }

  @Test
  void loginRejectsWrongPassword() {
    assertThrows(InvalidCredentialsException.class, () -> service.login("alice", "wrong", "laptop"));
  }

  @Test
  void refreshRotatesAndInvalidatesTheOldToken() {
    TokenPair first = service.login("alice", "secret", "laptop");

    TokenPair second = service.refresh(first.refreshToken());

    assertNotEquals(first.refreshToken(), second.refreshToken());
    assertTrue(!refreshTokens.active(first.refreshToken()));
    assertTrue(refreshTokens.active(second.refreshToken()));
  }

  @Test
  void logoutRevokesRefreshToken() {
    TokenPair pair = service.login("alice", "secret", "laptop");

    service.logout(pair.refreshToken());

    assertTrue(!refreshTokens.active(pair.refreshToken()));
  }

  private static IdentityProperties properties() {
    IdentityProperties properties = new IdentityProperties();
    properties.setSecret("01234567890123456789012345678901");
    properties.setIssuer("deepersonal-test");
    return properties;
  }

  private static final class InMemoryUsers implements UserAccountRepository {

    private final Map<String, UserAccount> byLogin = new HashMap<>();
    private final Map<String, UserAccount> byId = new HashMap<>();

    @Override
    public Optional<UserAccount> findByLogin(String login) {
      return Optional.ofNullable(byLogin.get(login));
    }

    @Override
    public Optional<UserAccount> findById(String id) {
      return Optional.ofNullable(byId.get(id));
    }

    @Override
    public java.util.List<String> findRoleCodes(String userId) {
      return java.util.List.of("ADMIN");
    }
  }

  private static final class InMemoryRefreshTokens implements RefreshTokenRepository {

    private final Map<String, RefreshToken> byHash = new HashMap<>();

    @Override
    public void save(RefreshToken token) {
      byHash.put(token.tokenHash(), token);
    }

    @Override
    public Optional<RefreshToken> findActiveByHash(String tokenHash, Instant now) {
      return Optional.ofNullable(byHash.get(tokenHash))
          .filter(token -> token.revokedAt() == null && token.expiresAt().isAfter(now));
    }

    @Override
    public void revoke(String tokenHash, Instant now) {
      RefreshToken token = byHash.get(tokenHash);
      if (token != null && token.revokedAt() == null) {
        byHash.put(tokenHash, new RefreshToken(
            token.id(),
            token.userId(),
            token.deviceName(),
            token.tokenHash(),
            token.expiresAt(),
            now,
            token.createdAt()));
      }
    }

    private boolean active(String rawToken) {
      String hash = sha256(rawToken);
      Instant now = Instant.now();
      return findActiveByHash(hash, now).isPresent();
    }

    private static String sha256(String value) {
      try {
        byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return java.util.HexFormat.of().formatHex(digest);
      } catch (java.security.NoSuchAlgorithmException error) {
        throw new IllegalStateException(error);
      }
    }
  }
}
