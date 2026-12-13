package com.deepersonal.deepersonal.server.skill.infrastructure;

import com.deepersonal.deepersonal.server.skill.domain.SkillResourceRow;
import com.deepersonal.deepersonal.server.skill.domain.SkillRow;
import com.deepersonal.deepersonal.server.skill.domain.SkillVersionRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** MyBatis access for SKILL definitions, versions, and resources. */
@Mapper
public interface SkillMapper {

  @Select("""
      SELECT id, org_id AS orgId, owner_id AS ownerId, name, display_name AS displayName,
             description, when_to_use AS whenToUse, category, visibility, status,
             current_version AS currentVersion, pending_version AS pendingVersion,
             created_at AS createdAt, updated_at AS updatedAt
      FROM skill_definition
      WHERE org_id = #{orgId} AND owner_id = #{ownerId} AND deleted_at IS NULL
      ORDER BY updated_at DESC
      """)
  List<SkillRow> findByOwner(@Param("orgId") String orgId, @Param("ownerId") String ownerId);

  @Select("""
      <script>
      SELECT id, org_id AS orgId, owner_id AS ownerId, name, display_name AS displayName,
             description, when_to_use AS whenToUse, category, visibility, status,
             current_version AS currentVersion, pending_version AS pendingVersion,
             created_at AS createdAt, updated_at AS updatedAt
      FROM skill_definition
      WHERE org_id = #{orgId} AND deleted_at IS NULL
      <if test="status != null and status != ''">AND status = #{status}</if>
      ORDER BY updated_at DESC
      </script>
      """)
  List<SkillRow> findByOrg(@Param("orgId") String orgId, @Param("status") String status);

  @Select("""
      SELECT id, org_id AS orgId, owner_id AS ownerId, name, display_name AS displayName,
             description, when_to_use AS whenToUse, category, visibility, status,
             current_version AS currentVersion, pending_version AS pendingVersion,
             created_at AS createdAt, updated_at AS updatedAt
      FROM skill_definition
      WHERE org_id = #{orgId} AND deleted_at IS NULL
        AND ((owner_id = #{ownerId} AND status != 'DISABLED')
          OR (visibility = 'PUBLIC' AND status = 'PUBLISHED'))
      ORDER BY name
      """)
  List<SkillRow> findAvailable(@Param("orgId") String orgId, @Param("ownerId") String ownerId);

  @Select("""
      SELECT id, org_id AS orgId, owner_id AS ownerId, name, display_name AS displayName,
             description, when_to_use AS whenToUse, category, visibility, status,
             current_version AS currentVersion, pending_version AS pendingVersion,
             created_at AS createdAt, updated_at AS updatedAt
      FROM skill_definition WHERE id = #{id} AND deleted_at IS NULL
      """)
  SkillRow findById(@Param("id") String id);

  @Select("SELECT COUNT(*) FROM skill_definition WHERE org_id = #{orgId} AND name = #{name} AND deleted_at IS NULL")
  long countName(@Param("orgId") String orgId, @Param("name") String name);

  @Insert("""
      INSERT INTO skill_definition(id, org_id, owner_id, name, display_name, description,
        when_to_use, category, visibility, status, current_version, pending_version, created_at, updated_at)
      VALUES(#{id}, #{orgId}, #{ownerId}, #{name}, #{displayName}, #{description},
        #{whenToUse}, #{category}, #{visibility}, #{status}, #{currentVersion}, #{pendingVersion}, #{now}, #{now})
      """)
  void insert(@Param("id") String id, @Param("orgId") String orgId, @Param("ownerId") String ownerId,
      @Param("name") String name, @Param("displayName") String displayName,
      @Param("description") String description, @Param("whenToUse") String whenToUse,
      @Param("category") String category, @Param("visibility") String visibility,
      @Param("status") String status, @Param("currentVersion") Integer currentVersion,
      @Param("pendingVersion") Integer pendingVersion, @Param("now") LocalDateTime now);

  @Update("""
      UPDATE skill_definition
      SET display_name = #{displayName}, description = #{description}, when_to_use = #{whenToUse},
          category = #{category}, visibility = #{visibility}, status = #{status},
          current_version = #{currentVersion}, pending_version = #{pendingVersion}, updated_at = #{now}
      WHERE id = #{id}
      """)
  void update(@Param("id") String id, @Param("displayName") String displayName,
      @Param("description") String description, @Param("whenToUse") String whenToUse,
      @Param("category") String category, @Param("visibility") String visibility,
      @Param("status") String status, @Param("currentVersion") Integer currentVersion,
      @Param("pendingVersion") Integer pendingVersion, @Param("now") LocalDateTime now);

  @Update("UPDATE skill_definition SET status = 'DISABLED', updated_at = #{now} WHERE id = #{id}")
  void disable(@Param("id") String id, @Param("now") LocalDateTime now);

  @Update("UPDATE skill_definition SET status = 'DELETED', deleted_at = #{now}, updated_at = #{now} WHERE id = #{id}")
  void markDeleted(@Param("id") String id, @Param("now") LocalDateTime now);

  @Select("""
      SELECT id, skill_id AS skillId, version, content, change_note AS changeNote, status,
             review_comment AS reviewComment, created_by AS createdBy,
             created_at AS createdAt, published_at AS publishedAt
      FROM skill_version WHERE skill_id = #{skillId} ORDER BY version DESC
      """)
  List<SkillVersionRow> findVersions(@Param("skillId") String skillId);

  @Select("""
      SELECT id, skill_id AS skillId, version, content, change_note AS changeNote, status,
             review_comment AS reviewComment, created_by AS createdBy,
             created_at AS createdAt, published_at AS publishedAt
      FROM skill_version WHERE skill_id = #{skillId} AND version = #{version}
      """)
  SkillVersionRow findVersion(@Param("skillId") String skillId, @Param("version") int version);

  @Insert("""
      INSERT INTO skill_version(id, skill_id, version, content, change_note, status,
        created_by, created_at, published_at)
      VALUES(#{id}, #{skillId}, #{version}, #{content}, #{changeNote}, #{status},
        #{createdBy}, #{now}, #{publishedAt})
      """)
  void insertVersion(@Param("id") String id, @Param("skillId") String skillId,
      @Param("version") int version, @Param("content") String content,
      @Param("changeNote") String changeNote, @Param("status") String status,
      @Param("createdBy") String createdBy, @Param("now") LocalDateTime now,
      @Param("publishedAt") LocalDateTime publishedAt);

  @Update("""
      UPDATE skill_version SET status = #{status}, review_comment = #{comment},
        published_at = #{publishedAt} WHERE skill_id = #{skillId} AND version = #{version}
      """)
  void reviewVersion(@Param("skillId") String skillId, @Param("version") int version,
      @Param("status") String status, @Param("comment") String comment,
      @Param("publishedAt") LocalDateTime publishedAt);

  @Select("""
      SELECT id, version_id AS versionId, file_name AS fileName, mime_type AS mimeType,
             size_bytes AS sizeBytes, created_at AS createdAt
      FROM skill_resource WHERE version_id = #{versionId} ORDER BY file_name
      """)
  List<SkillResourceRow> findResources(@Param("versionId") String versionId);

  @Select("""
      SELECT id, version_id AS versionId, file_name AS fileName, mime_type AS mimeType,
             size_bytes AS sizeBytes, content, created_at AS createdAt
      FROM skill_resource WHERE version_id = #{versionId} ORDER BY file_name
      """)
  List<SkillResourceRow> findResourcesWithContent(@Param("versionId") String versionId);

  @Select("SELECT COALESCE(SUM(size_bytes), 0) FROM skill_resource WHERE version_id = #{versionId}")
  long resourceBytes(@Param("versionId") String versionId);

  @Insert("""
      INSERT INTO skill_resource(id, version_id, file_name, mime_type, size_bytes, content, created_at)
      VALUES(#{id}, #{versionId}, #{fileName}, #{mimeType}, #{sizeBytes}, #{content}, #{now})
      """)
  void insertResource(@Param("id") String id, @Param("versionId") String versionId,
      @Param("fileName") String fileName, @Param("mimeType") String mimeType,
      @Param("sizeBytes") long sizeBytes, @Param("content") byte[] content,
      @Param("now") LocalDateTime now);

  @Delete("DELETE FROM skill_resource WHERE id = #{id}")
  void deleteResource(@Param("id") String id);
}
