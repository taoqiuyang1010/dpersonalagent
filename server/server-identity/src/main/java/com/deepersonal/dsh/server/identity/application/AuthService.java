package com.deepersonal.deepersonal.server.identity.application;

import com.deepersonal.deepersonal.server.identity.domain.RefreshToken;
import com.deepersonal.deepersonal.server.identity.domain.RefreshTokenRepository;
import com.deepersonal.deepersonal.server.identity.domain.UserAccount;
import com.deepersonal.deepersonal.server.identity.domain.UserAccountRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Authenticates users and manages rotating refresh tokens. */
@Service
public class AuthService {

  private static final String ACTIVE = "ACTIVE";
  private static final int REFRESH_BYTES = 32;

  private final UserAccountRepository users;
  private final RefreshTokenRepository refreshTokens;
  private final PasswordEncoder passwordEncoder;
  private final JwtTokenService jwtTokenService;
  private final IdentityProperties properties;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the service.
   *
   * @param users user repository
   * @param refreshTokens refresh-token repository
   * @param passwordEncoder password encoder
   * @param jwtTokenService access-token service
   * @param properties JWT settings
   */
  public AuthService(
      UserAccountRepository users,
      RefreshTokenRepository refreshTokens,
      PasswordEncoder passwordEncoder,
      JwtTokenService jwtTokenService,
      IdentityProperties properties) {
    this.users = users;
    this.refreshTokens = refreshTokens;
    this.passwordEncoder = passwordEncoder;
    this.jwtTokenService = jwtTokenService;
    this.properties = properties;
  }

  /**
   * Authenticates a login and issues a token pair.
   *
   * @param login login name
   * @param password raw password
   * @param deviceName optional device label
   * @return the issued pair
   */
  @Transactional
  public TokenPair login(String login, String password, String deviceName) {
    UserAccount user = users.findByLogin(login)
        .filter(candidate -> ACTIVE.equals(candidate.status()))
        .filter(candidate -> candidate.passwordHash() != null)
        .orElseThrow(InvalidCredentialsException::new);
    if (!passwordEncoder.matches(password, user.passwordHash())) {
      throw new InvalidCredentialsException();
    }
    String refreshToken = issueRefreshToken(user.id(), normalizeDevice(deviceName));
    return new TokenPair(
        jwtTokenService.issueAccessToken(user, users.findRoleCodes(user.id())),
        refreshToken,
        "Bearer",
        properties.getAccessTtl().toSeconds());
  }

  /**
   * Rotates a refresh token and issues a new pair.
   *
   * @param rawRefreshToken current refresh token
   * @return the new pair
   */
  @Transactional
  public TokenPair refresh(String rawRefreshToken) {
    Instant now = Instant.now();
    String hash = hash(rawRefreshToken);
    RefreshToken stored = refreshTokens.findActiveByHash(hash, now)
        .orElseThrow(InvalidCredentialsException::new);
    refreshTokens.revoke(hash, now);
    UserAccount user = users.findById(stored.userId())
        .filter(candidate -> ACTIVE.equals(candidate.status()))
        .orElseThrow(InvalidCredentialsException::new);
    String nextRefreshToken = issueRefreshToken(user.id(), stored.deviceName());
    return new TokenPair(
        jwtTokenService.issueAccessToken(user, users.findRoleCodes(user.id())),
        nextRefreshToken,
        "Bearer",
        properties.getAccessTtl().toSeconds());
  }

  /**
   * Revokes a refresh token. Unknown tokens are ignored.
   *
   * @param rawRefreshToken refresh token to revoke
   */
  @Transactional
  public void logout(String rawRefreshToken) {
    refreshTokens.revoke(hash(rawRefreshToken), Instant.now());
  }

  private String issueRefreshToken(String userId, String deviceName) {
    byte[] bytes = new byte[REFRESH_BYTES];
    random.nextBytes(bytes);
    String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    Instant now = Instant.now();
    RefreshToken token = new RefreshToken(
        UUID.randomUUID().toString(),
        userId,
        deviceName,
        hash(raw),
        now.plus(properties.getRefreshTtl()),
        null,
        now);
    refreshTokens.save(token);
    return raw;
  }

  private static String normalizeDevice(String deviceName) {
    return deviceName == null || deviceName.isBlank() ? "unknown" : deviceName;
  }

  private static String hash(String value) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException error) {
      throw new IllegalStateException("SHA-256 is not available", error);
    }
  }
}
