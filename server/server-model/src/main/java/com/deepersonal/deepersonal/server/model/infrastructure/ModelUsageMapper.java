package com.deepersonal.deepersonal.server.model.infrastructure;

import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** Reads and accumulates model token usage. */
@Mapper
public interface ModelUsageMapper {

  /**
   * Reads total tokens for one user and model.
   *
   * @param orgId organization id
   * @param userId user id
   * @param modelId model id
   * @return total tokens, or null when no row exists
   */
  @Select("""
      SELECT total_tokens FROM model_usage
      WHERE org_id = #{orgId} AND user_id = #{userId} AND model_id = #{modelId}
      """)
  Long findTotalTokens(
      @Param("orgId") String orgId,
      @Param("userId") String userId,
      @Param("modelId") String modelId);

  /**
   * Accumulates one usage row.
   *
   * @param orgId organization id
   * @param userId user id
   * @param modelId model id
   * @param promptTokens prompt tokens
   * @param completionTokens completion tokens
   * @param totalTokens total tokens
   */
  @Insert("""
      INSERT INTO model_usage
        (org_id, user_id, model_id, prompt_tokens, completion_tokens,
         total_tokens, request_count, updated_at)
      VALUES
        (#{orgId}, #{userId}, #{modelId}, #{promptTokens}, #{completionTokens},
         #{totalTokens}, 1, CURRENT_TIMESTAMP(6))
      ON DUPLICATE KEY UPDATE
        prompt_tokens = prompt_tokens + #{promptTokens},
        completion_tokens = completion_tokens + #{completionTokens},
        total_tokens = total_tokens + #{totalTokens},
        request_count = request_count + 1,
        updated_at = CURRENT_TIMESTAMP(6)
      """)
  void add(
      @Param("orgId") String orgId,
      @Param("userId") String userId,
      @Param("modelId") String modelId,
      @Param("promptTokens") long promptTokens,
      @Param("completionTokens") long completionTokens,
      @Param("totalTokens") long totalTokens);

  /**
   * Lists usage rows for the admin monitoring view.
   *
   * @param orgId organization id
   * @param query optional user login or display-name search
   * @param modelId optional model id
   * @param from inclusive start instant
   * @param to exclusive end instant
   * @param limit row limit
   * @return usage rows ordered by total tokens
   */
  @Select("""
      SELECT u.user_id, au.login, au.display_name,
             u.model_id, m.display_name AS model_display_name,
             u.prompt_tokens, u.completion_tokens, u.total_tokens,
             u.request_count, u.updated_at
      FROM model_usage u
      JOIN app_user au ON au.id = u.user_id
      JOIN model m ON m.id = u.model_id
      WHERE u.org_id = #{orgId}
        AND (#{query} IS NULL
             OR au.login LIKE CONCAT('%', #{query}, '%')
             OR au.display_name LIKE CONCAT('%', #{query}, '%'))
        AND (#{modelId} IS NULL OR u.model_id = #{modelId})
        AND (#{from} IS NULL OR u.updated_at >= #{from})
        AND (#{to} IS NULL OR u.updated_at < #{to})
      ORDER BY u.total_tokens DESC
      LIMIT #{limit}
      """)
  List<UsageRow> findUsage(
      @Param("orgId") String orgId,
      @Param("query") String query,
      @Param("modelId") String modelId,
      @Param("from") java.time.Instant from,
      @Param("to") java.time.Instant to,
      @Param("limit") int limit);
}
