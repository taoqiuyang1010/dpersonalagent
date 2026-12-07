package com.deepersonal.deepersonal.server.skill.application;

import java.time.LocalDateTime;
import java.util.List;

/** Wire models for SKILL management. */
public final class SkillDto {
  private SkillDto() {}

  /** One SKILL row shown in a list. */
  public record Summary(
      String id,
      String name,
      String displayName,
      String description,
      String whenToUse,
      String category,
      String visibility,
      String status,
      Integer currentVersion,
      Integer pendingVersion,
      String ownerId,
      boolean canManage,
      boolean canReview,
      LocalDateTime updatedAt) {}

  /** One historical version. */
  public record VersionView(
      int version,
      String status,
      String changeNote,
      String reviewComment,
      LocalDateTime createdAt,
      LocalDateTime publishedAt) {}

  /** One stored resource without its bytes. */
  public record ResourceView(String id, String fileName, String mimeType, long sizeBytes) {}

  /** Full detail with the current or pending body. */
  public record Detail(
      Summary summary,
      Integer editingVersion,
      String body,
      List<VersionView> versions,
      List<ResourceView> resources) {}

  /** Create or update payload. */
  public record SaveRequest(
      String name,
      String displayName,
      String description,
      String whenToUse,
      String category,
      String visibility,
      String body,
      String changeNote) {}

  /** Review decision. */
  public record ReviewRequest(String decision, String comment) {}

  /** One materialized skill for the desktop filesystem provider. */
  public record SyncSkill(
      String name,
      String displayName,
      String description,
      String visibility,
      int version,
      String content,
      List<SyncResource> resources) {}

  /** One resource encoded for JSON transport. */
  public record SyncResource(String path, String mimeType, String base64) {}
}
