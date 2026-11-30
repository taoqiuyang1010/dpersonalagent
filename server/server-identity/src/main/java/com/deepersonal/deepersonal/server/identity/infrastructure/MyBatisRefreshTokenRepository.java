package com.deepersonal.deepersonal.server.identity.infrastructure;

import com.deepersonal.deepersonal.server.identity.domain.RefreshToken;
import com.deepersonal.deepersonal.server.identity.domain.RefreshTokenRepository;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** MyBatis-backed refresh-token storage. */
@Repository
public class MyBatisRefreshTokenRepository implements RefreshTokenRepository {

  private final RefreshTokenMapper mapper;

  /**
   * Creates the repository.
   *
   * @param mapper MyBatis mapper
   */
  public MyBatisRefreshTokenRepository(RefreshTokenMapper mapper) {
    this.mapper = mapper;
  }

  @Override
  @Transactional
  public void save(RefreshToken token) {
    RefreshTokenRow row = new RefreshTokenRow();
    row.setId(token.id());
    row.setUserId(token.userId());
    row.setDeviceName(token.deviceName());
    row.setTokenHash(token.tokenHash());
    row.setExpiresAt(token.expiresAt());
    row.setRevokedAt(token.revokedAt());
    row.setCreatedAt(token.createdAt());
    mapper.insert(row);
  }

  @Override
  public Optional<RefreshToken> findActiveByHash(String tokenHash, Instant now) {
    return Optional.ofNullable(mapper.findActive(tokenHash, now))
        .map(row -> new RefreshToken(
            row.getId(),
            row.getUserId(),
            row.getDeviceName(),
            row.getTokenHash(),
            row.getExpiresAt(),
            row.getRevokedAt(),
            row.getCreatedAt()));
  }

  @Override
  @Transactional
  public void revoke(String tokenHash, Instant now) {
    mapper.revoke(tokenHash, now);
  }
}
