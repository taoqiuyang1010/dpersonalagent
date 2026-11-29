package com.deepersonal.deepersonal.server.identity.domain;

import java.time.Instant;
import java.util.Optional;

/** Stores and revokes refresh tokens. */
public interface RefreshTokenRepository {

  /**
   * Persists a refresh-token record.
   *
   * @param token record to persist
   */
  void save(RefreshToken token);

  /**
   * Finds an unexpired, unrevoked record by token hash.
   *
   * @param tokenHash SHA-256 hex digest of the raw token
   * @param now current instant
   * @return the active record, or empty
   */
  Optional<RefreshToken> findActiveByHash(String tokenHash, Instant now);

  /**
   * Revokes a token by hash. Revoking an already revoked or unknown token is a no-op.
   *
   * @param tokenHash SHA-256 hex digest of the raw token
   * @param now revocation instant
   */
  void revoke(String tokenHash, Instant now);
}
