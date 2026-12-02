package com.deepersonal.deepersonal.server.knowledge.infrastructure;

import java.time.Instant;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** Reads and writes organization-scoped system settings. */
@Mapper
public interface SystemSettingMapper {

  /**
   * Reads one setting.
   *
   * @param orgId organization id
   * @param key setting key
   * @return stored value or {@code null}
   */
  @Select("""
      SELECT setting_value FROM system_setting
      WHERE org_id = #{orgId} AND setting_key = #{key}
      """)
  String find(@Param("orgId") String orgId, @Param("key") String key);

  /**
   * Upserts one setting.
   *
   * @param orgId organization id
   * @param key setting key
   * @param value setting value
   * @param now update instant
   */
  @Insert("""
      INSERT INTO system_setting (org_id, setting_key, setting_value, updated_at)
      VALUES (#{orgId}, #{key}, #{value}, #{now})
      ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value), updated_at = VALUES(updated_at)
      """)
  void put(
      @Param("orgId") String orgId,
      @Param("key") String key,
      @Param("value") String value,
      @Param("now") Instant now);
}
