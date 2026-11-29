package com.deepersonal.deepersonal.server.identity.infrastructure;

import java.time.Instant;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** Reads and writes {@code refresh_token}. */
@Mapper
public interface RefreshTokenMapper {

  /**
   * Inserts one refresh-token record.
   *
   * @param row record to insert
   */
  @Insert("""
      INSERT INTO refresh_token
        (id, user_id, device_name, token_hash, expires_at, revoked_at, created_at)
      VALUES
        (#{id}, #{userId}, #{deviceName}, #{tokenHash}, #{expiresAt}, #{revokedAt}, #{createdAt})
      """)
  void insert(RefreshTokenRow row);

  /**
   * Finds an unexpired, unrevoked record by hash.
   *
   * @param tokenHash SHA-256 hex digest
   * @param now current instant
   * @return the row, or {@code null}
   */
  @Select("""
      SELECT id, user_id, device_name, token_hash, expires_at, revoked_at, created_at
      FROM refresh_token
      WHERE token_hash = #{tokenHash}
        AND revoked_at IS NULL
        AND expires_at > #{now}
      """)
  RefreshTokenRow findActive(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

  /**
   * Revokes a token by hash.
   *
   * @param tokenHash SHA-256 hex digest
   * @param now revocation instant
   * @return the number of affected rows
   */
  @Update("""
      UPDATE refresh_token
      SET revoked_at = #{now}
      WHERE token_hash = #{tokenHash}
        AND revoked_at IS NULL
      """)
  int revoke(@Param("tokenHash") String tokenHash, @Param("now") Instant now);
}
