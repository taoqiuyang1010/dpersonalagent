package com.deepersonal.deepersonal.server.model.infrastructure;

import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** Reads and writes model catalog entries. */
@Mapper
public interface ModelMapper {

  /**
   * Lists models for one provider.
   *
   * @param providerId provider id
   * @return models ordered by display name
   */
  @Select("""
      SELECT id, provider_id, upstream_name, display_name, context_window,
             max_output_tokens, capabilities, enabled, created_at
      FROM model
      WHERE provider_id = #{providerId} AND deleted_at IS NULL
      ORDER BY display_name
      """)
  List<ModelRow> findByProvider(@Param("providerId") String providerId);

  /**
   * Lists every model of one organization through its providers.
   *
   * @param orgId organization id
   * @return models including disabled ones, ordered by provider then display name
   */
  @Select("""
      SELECT m.id, m.provider_id, m.upstream_name, m.display_name, m.context_window,
             m.max_output_tokens, m.capabilities, m.enabled, m.created_at,
             p.name AS provider_name
      FROM model m
      JOIN model_provider p ON p.id = m.provider_id
      WHERE p.org_id = #{orgId}
        AND m.deleted_at IS NULL
      ORDER BY p.name, m.display_name
      """)
  List<ModelRow> findByOrg(@Param("orgId") String orgId);

  /**
   * Lists enabled models for an organization through enabled providers.
   *
   * @param orgId organization id
   * @return enabled models
   */
  @Select("""
      SELECT m.id, m.provider_id, m.upstream_name, m.display_name, m.context_window,
             m.max_output_tokens, m.capabilities, m.enabled, m.created_at,
             p.name AS provider_name
      FROM model m
      JOIN model_provider p ON p.id = m.provider_id
      WHERE p.org_id = #{orgId}
        AND p.enabled = TRUE
        AND m.enabled = TRUE
        AND m.deleted_at IS NULL
      ORDER BY p.name, m.display_name
      """)
  List<ModelRow> findEnabledByOrg(@Param("orgId") String orgId);

  /**
   * Finds one model.
   *
   * @param id model id
   * @return the row, or {@code null}
   */
  @Select("""
      SELECT id, provider_id, upstream_name, display_name, context_window,
             max_output_tokens, capabilities, enabled, created_at
      FROM model
      WHERE id = #{id} AND deleted_at IS NULL
      """)
  ModelRow findById(@Param("id") String id);

  /**
   * Counts models with an upstream name in one provider.
   *
   * @param providerId provider id
   * @param upstreamName upstream model name
   * @return matching row count
   */
  @Select("""
      SELECT COUNT(*) FROM model
      WHERE provider_id = #{providerId} AND upstream_name = #{upstreamName}
        AND deleted_at IS NULL
      """)
  long countByProviderAndUpstream(
      @Param("providerId") String providerId,
      @Param("upstreamName") String upstreamName);

  /**
   * Counts other models with an upstream name in one provider.
   *
   * @param providerId provider id
   * @param upstreamName upstream model name
   * @param excludeId model id to exclude
   * @return matching row count
   */
  @Select("""
      SELECT COUNT(*) FROM model
      WHERE provider_id = #{providerId} AND upstream_name = #{upstreamName}
        AND id <> #{excludeId} AND deleted_at IS NULL
      """)
  long countByProviderAndUpstreamExcluding(
      @Param("providerId") String providerId,
      @Param("upstreamName") String upstreamName,
      @Param("excludeId") String excludeId);

  /**
   * Inserts one model.
   *
   * @param row model row
   */
  @Insert("""
      INSERT INTO model
        (id, provider_id, upstream_name, display_name, context_window,
         max_output_tokens, capabilities, enabled, created_at)
      VALUES
        (#{id}, #{providerId}, #{upstreamName}, #{displayName}, #{contextWindow},
         #{maxOutputTokens}, #{capabilities}, #{enabled}, #{createdAt})
      """)
  void insert(ModelRow row);

  /**
   * Updates a model's enabled flag.
   *
   * @param id model id
   * @param enabled next flag
   * @return affected row count
   */
  @Update("UPDATE model SET enabled = #{enabled} WHERE id = #{id} AND deleted_at IS NULL")
  int updateEnabled(@Param("id") String id, @Param("enabled") boolean enabled);

  /**
   * Updates editable catalog fields.
   *
   * @param row model row with the next values
   * @return affected row count
   */
  @Update("""
      UPDATE model
      SET upstream_name = #{upstreamName}, display_name = #{displayName},
          context_window = #{contextWindow}, max_output_tokens = #{maxOutputTokens},
          capabilities = #{capabilities}, enabled = #{enabled}
      WHERE id = #{id} AND deleted_at IS NULL
      """)
  int update(ModelRow row);

  /**
   * Soft-deletes one model while preserving usage history.
   *
   * @param id model id
   * @param now deletion instant
   * @return affected row count
   */
  @Update("UPDATE model SET deleted_at = #{now}, enabled = FALSE WHERE id = #{id} AND deleted_at IS NULL")
  int softDelete(@Param("id") String id, @Param("now") java.time.Instant now);
}
