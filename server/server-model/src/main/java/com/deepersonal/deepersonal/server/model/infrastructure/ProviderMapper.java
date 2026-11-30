package com.deepersonal.deepersonal.server.model.infrastructure;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** Reads and writes model providers. */
@Mapper
public interface ProviderMapper {

  /**
   * Lists providers for one organization.
   *
   * @param orgId organization id
   * @return providers ordered by name
   */
  @Select("""
      SELECT id, org_id, kind, name, base_url, api_key_ciphertext, key_version,
             enabled, created_at, updated_at
      FROM model_provider
      WHERE org_id = #{orgId}
      ORDER BY name
      """)
  List<ProviderRow> findByOrg(@Param("orgId") String orgId);

  /**
   * Finds one provider.
   *
   * @param id provider id
   * @return the row, or {@code null}
   */
  @Select("""
      SELECT id, org_id, kind, name, base_url, api_key_ciphertext, key_version,
             enabled, created_at, updated_at
      FROM model_provider
      WHERE id = #{id}
      """)
  ProviderRow findById(@Param("id") String id);

  /**
   * Counts providers with a name in one organization.
   *
   * @param orgId organization id
   * @param name provider name
   * @return matching row count
   */
  @Select("SELECT COUNT(*) FROM model_provider WHERE org_id = #{orgId} AND name = #{name}")
  long countByOrgAndName(@Param("orgId") String orgId, @Param("name") String name);

  /**
   * Counts other providers with a name in one organization.
   *
   * @param orgId organization id
   * @param name provider name
   * @param excludeId provider id to exclude
   * @return matching row count
   */
  @Select("""
      SELECT COUNT(*) FROM model_provider
      WHERE org_id = #{orgId} AND name = #{name} AND id <> #{excludeId}
      """)
  long countByOrgAndNameExcluding(
      @Param("orgId") String orgId,
      @Param("name") String name,
      @Param("excludeId") String excludeId);

  /**
   * Inserts one provider.
   *
   * @param row provider row
   */
  @Insert("""
      INSERT INTO model_provider
        (id, org_id, kind, name, base_url, api_key_ciphertext, key_version,
         enabled, created_at, updated_at)
      VALUES
        (#{id}, #{orgId}, #{kind}, #{name}, #{baseUrl}, #{apiKeyCiphertext}, #{keyVersion},
         #{enabled}, #{createdAt}, #{updatedAt})
      """)
  void insert(ProviderRow row);

  /**
   * Updates a provider's enabled flag.
   *
   * @param id provider id
   * @param enabled next flag
   * @param updatedAt update instant
   * @return affected row count
   */
  @Update("""
      UPDATE model_provider
      SET enabled = #{enabled}, updated_at = #{updatedAt}
      WHERE id = #{id}
      """)
  int updateEnabled(
      @Param("id") String id,
      @Param("enabled") boolean enabled,
      @Param("updatedAt") Instant updatedAt);

  /**
   * Updates provider metadata.
   *
   * @param id provider id
   * @param kind provider kind
   * @param name display name
   * @param baseUrl upstream base URL
   * @param enabled enabled flag
   * @param updatedAt update instant
   * @return affected row count
   */
  @Update("""
      UPDATE model_provider
      SET kind = #{kind}, name = #{name}, base_url = #{baseUrl},
          enabled = #{enabled}, updated_at = #{updatedAt}
      WHERE id = #{id}
      """)
  int updateMetadata(
      @Param("id") String id,
      @Param("kind") String kind,
      @Param("name") String name,
      @Param("baseUrl") String baseUrl,
      @Param("enabled") boolean enabled,
      @Param("updatedAt") Instant updatedAt);

  /**
   * Replaces a provider's encrypted secret and key version.
   *
   * @param id provider id
   * @param ciphertext encrypted secret
   * @param keyVersion next key version
   * @param updatedAt update instant
   * @return affected row count
   */
  @Update("""
      UPDATE model_provider
      SET api_key_ciphertext = #{ciphertext}, key_version = #{keyVersion},
          updated_at = #{updatedAt}
      WHERE id = #{id}
      """)
  int updateSecret(
      @Param("id") String id,
      @Param("ciphertext") String ciphertext,
      @Param("keyVersion") int keyVersion,
      @Param("updatedAt") Instant updatedAt);
}
