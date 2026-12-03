package com.deepersonal.deepersonal.server.model.infrastructure;

import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** Reads and writes model access rules. */
@Mapper
public interface ModelAccessRuleMapper {

  /**
   * Lists rules for one organization, optionally narrowed to one model.
   *
   * @param orgId organization id
   * @param modelId optional model id
   * @return rules ordered newest first
   */
  @Select("""
      SELECT id, org_id, model_id, subject_type, subject_id, token_quota, enabled, created_at
      FROM model_access_rule
      WHERE org_id = #{orgId}
        AND (#{modelId} IS NULL OR model_id = #{modelId})
      ORDER BY created_at DESC
      """)
  List<AccessRuleRow> findByOrg(
      @Param("orgId") String orgId,
      @Param("modelId") String modelId);

  /**
   * Lists enabled rules for one organization.
   *
   * @param orgId organization id
   * @return enabled rules
   */
  @Select("""
      SELECT id, org_id, model_id, subject_type, subject_id, token_quota, enabled, created_at
      FROM model_access_rule
      WHERE org_id = #{orgId} AND enabled = TRUE
      """)
  List<AccessRuleRow> findEnabledByOrg(@Param("orgId") String orgId);

  /**
   * Inserts one rule.
   *
   * @param row rule row
   */
  @Insert("""
      INSERT INTO model_access_rule
        (id, org_id, model_id, subject_type, subject_id, token_quota, enabled, created_at)
      VALUES
        (#{id}, #{orgId}, #{modelId}, #{subjectType}, #{subjectId}, #{tokenQuota},
         #{enabled}, #{createdAt})
      """)
  void insert(AccessRuleRow row);

  /**
   * Deletes one rule in one organization.
   *
   * @param id rule id
   * @param orgId organization id
   * @return affected row count
   */
  @Delete("DELETE FROM model_access_rule WHERE id = #{id} AND org_id = #{orgId}")
  int delete(@Param("id") String id, @Param("orgId") String orgId);

  /**
   * Deletes every rule for one model before the model is removed.
   *
   * @param orgId organization id
   * @param modelId model id
   * @return affected row count
   */
  @Delete("DELETE FROM model_access_rule WHERE org_id = #{orgId} AND model_id = #{modelId}")
  int deleteByModel(@Param("orgId") String orgId, @Param("modelId") String modelId);
}
