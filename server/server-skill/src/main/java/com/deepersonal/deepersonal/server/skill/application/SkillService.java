package com.deepersonal.deepersonal.server.skill.application;

import com.deepersonal.deepersonal.server.skill.domain.SkillResourceRow;
import com.deepersonal.deepersonal.server.skill.domain.SkillRow;
import com.deepersonal.deepersonal.server.skill.domain.SkillVersionRow;
import com.deepersonal.deepersonal.server.skill.infrastructure.SkillMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** Creates, reviews, versions, and materializes managed SKILLs. */
@Service
public class SkillService {
  private static final int MAX_NAME = 64;
  private static final int MAX_DISPLAY = 100;
  private static final int MAX_DESCRIPTION = 500;
  private static final int MAX_WHEN = 1000;
  private static final int MAX_BODY = 100_000;
  private static final long MAX_RESOURCE_BYTES = 20L * 1024 * 1024;
  private static final long MAX_TOTAL_BYTES = 100L * 1024 * 1024;

  private final SkillMapper skills;

  public SkillService(SkillMapper skills) {
    this.skills = skills;
  }

  /** Lists SKILLs owned by the caller. */
  public List<SkillDto.Summary> mine(String orgId, String userId, boolean canReview) {
    return skills.findByOwner(orgId, userId).stream()
        .map(row -> summary(row, userId, canReview))
        .toList();
  }

  /** Lists every SKILL visible to the caller, including published public entries. */
  public List<SkillDto.Summary> available(String orgId, String userId, boolean canReview) {
    return skills.findAvailable(orgId, userId).stream()
        .map(row -> summary(row, userId, canReview))
        .toList();
  }

  /** Lists every SKILL in the organization for an administrator. */
  public List<SkillDto.Summary> all(String orgId, String status, String userId, boolean canReview) {
    return skills.findByOrg(orgId, status).stream()
        .map(row -> summary(row, userId, canReview))
        .toList();
  }

  /** Returns one SKILL with its current or pending body and versions. */
  public SkillDto.Detail detail(String id, String userId, boolean admin) {
    SkillRow row = require(id);
    requireVisible(row, userId, admin);
    Integer editingVersion = row.getPendingVersion() != null ? row.getPendingVersion() : row.getCurrentVersion();
    String body = "";
    List<SkillDto.ResourceView> resources = List.of();
    if (editingVersion != null) {
      SkillVersionRow version = skills.findVersion(id, editingVersion);
      body = version == null ? "" : version.getContent();
      resources = skills.findResources(version == null ? "" : version.getId()).stream()
          .map(item -> new SkillDto.ResourceView(item.getId(), item.getFileName(), item.getMimeType(), item.getSizeBytes()))
          .toList();
    }
    List<SkillDto.VersionView> versions = skills.findVersions(id).stream()
        .map(item -> new SkillDto.VersionView(item.getVersion(), item.getStatus(), item.getChangeNote(),
            item.getReviewComment(), item.getCreatedAt(), item.getPublishedAt()))
        .toList();
    return new SkillDto.Detail(summary(row, userId, admin), editingVersion, body, versions, resources);
  }

  /** Creates a private or public SKILL. */
  @Transactional
  public SkillDto.Summary create(String orgId, String userId, SkillDto.SaveRequest request) {
    String name = requireName(request.name());
    String displayName = requireText(request.displayName(), "显示名", 2, MAX_DISPLAY);
    String description = requireText(request.description(), "描述", 1, MAX_DESCRIPTION);
    String whenToUse = optionalText(request.whenToUse(), MAX_WHEN);
    String category = optionalText(request.category(), 50);
    String visibility = visibility(request.visibility());
    String body = requireBody(request.body());
    if (skills.countName(orgId, name) > 0) throw conflict("SKILL 名称已存在");
    boolean privateSkill = "PRIVATE".equals(visibility);
    String status = privateSkill ? "PUBLISHED" : "PENDING";
    Integer current = privateSkill ? 1 : null;
    Integer pending = privateSkill ? null : 1;
    String id = UUID.randomUUID().toString();
    LocalDateTime now = LocalDateTime.now();
    skills.insert(id, orgId, userId, name, displayName, description, whenToUse, category,
        visibility, status, current, pending, now);
    skills.insertVersion(UUID.randomUUID().toString(), id, 1, body, request.changeNote(), status,
        userId, now, privateSkill ? now : null);
    return summary(skills.findById(id), userId, false);
  }

  /** Saves a new version; public SKILLs are queued for review. */
  @Transactional
  public SkillDto.Summary update(String id, String userId, boolean admin, SkillDto.SaveRequest request) {
    SkillRow row = require(id);
    if (!row.getOwnerId().equals(userId) && !admin) throw forbidden("只能修改自己的 SKILL");
    String displayName = requireText(request.displayName(), "显示名", 2, MAX_DISPLAY);
    String description = requireText(request.description(), "描述", 1, MAX_DESCRIPTION);
    String whenToUse = optionalText(request.whenToUse(), MAX_WHEN);
    String category = optionalText(request.category(), 50);
    String visibility = visibility(request.visibility());
    String body = requireBody(request.body());
    int next = Math.max(row.getCurrentVersion() == null ? 0 : row.getCurrentVersion(),
        row.getPendingVersion() == null ? 0 : row.getPendingVersion()) + 1;
    boolean privateSkill = "PRIVATE".equals(visibility);
    String status = privateSkill ? "PUBLISHED" : "PENDING";
    LocalDateTime now = LocalDateTime.now();
    skills.insertVersion(UUID.randomUUID().toString(), id, next, body, request.changeNote(),
        status, userId, now, privateSkill ? now : null);
    if (privateSkill) {
      skills.update(id, displayName, description, whenToUse, category, visibility,
          "PUBLISHED", next, null, now);
    } else {
      skills.update(id, displayName, description, whenToUse, category, visibility,
          row.getCurrentVersion() == null ? "PENDING" : "PUBLISHED", row.getCurrentVersion(), next, now);
    }
    return summary(skills.findById(id), userId, admin);
  }

  /** Disables a SKILL so it leaves the runtime catalog. */
  @Transactional
  public void disable(String id, String userId, boolean admin) {
    SkillRow row = require(id);
    if (!row.getOwnerId().equals(userId) && !admin) throw forbidden("只能停用自己的 SKILL");
    skills.disable(id, LocalDateTime.now());
  }

  /**
   * Archives a SKILL: it leaves every listing, its versions and resources stay for audit,
   * and the organization's name becomes reusable. The creator or an administrator may do it.
   */
  @Transactional
  public void remove(String id, String userId, boolean admin) {
    SkillRow row = require(id);
    if (!row.getOwnerId().equals(userId) && !admin) throw forbidden("只能删除自己的 SKILL");
    skills.markDeleted(id, LocalDateTime.now());
  }

  /** Approves or rejects the pending public version. */
  @Transactional
  public SkillDto.Summary review(String id, String adminId, SkillDto.ReviewRequest request) {
    SkillRow row = require(id);
    if (!"PUBLIC".equals(row.getVisibility())) throw conflict("私有 SKILL 不需要审核");
    Integer pending = row.getPendingVersion();
    if (pending == null) throw conflict("没有待审核版本");
    String decision = request.decision() == null ? "" : request.decision().trim().toUpperCase();
    LocalDateTime now = LocalDateTime.now();
    if ("APPROVE".equals(decision)) {
      skills.reviewVersion(id, pending, "PUBLISHED", request.comment(), now);
      skills.update(id, row.getDisplayName(), row.getDescription(), row.getWhenToUse(), row.getCategory(),
          "PUBLIC", "PUBLISHED", pending, null, now);
    } else if ("REJECT".equals(decision)) {
      skills.reviewVersion(id, pending, "REJECTED", request.comment(), null);
      skills.update(id, row.getDisplayName(), row.getDescription(), row.getWhenToUse(), row.getCategory(),
          "PUBLIC", row.getCurrentVersion() == null ? "REJECTED" : "PUBLISHED",
          row.getCurrentVersion(), null, now);
    } else {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "审核结果必须是 APPROVE 或 REJECT");
    }
    return summary(skills.findById(id), adminId, true);
  }

  /** Stores one resource on the pending or current version. */
  @Transactional
  public SkillDto.ResourceView uploadResource(String id, String userId, boolean admin, MultipartFile file) {
    SkillRow row = require(id);
    if (!row.getOwnerId().equals(userId) && !admin) throw forbidden("只能修改自己的 SKILL");
    Integer versionNumber = row.getPendingVersion() != null ? row.getPendingVersion() : row.getCurrentVersion();
    if (versionNumber == null) throw conflict("没有可上传资源的版本");
    SkillVersionRow version = skills.findVersion(id, versionNumber);
    String fileName = safeFileName(file.getOriginalFilename());
    if (file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "资源文件为空");
    if (file.getSize() > MAX_RESOURCE_BYTES) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
        "单个资源文件不能超过 20 MB");
    if (skills.resourceBytes(version.getId()) + file.getSize() > MAX_TOTAL_BYTES) {
      throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "资源文件总大小不能超过 100 MB");
    }
    String mime = file.getContentType() == null ? "application/octet-stream" : file.getContentType();
    String resourceId = UUID.randomUUID().toString();
    try {
      skills.insertResource(resourceId, version.getId(), fileName, mime, file.getSize(),
          file.getBytes(), LocalDateTime.now());
    } catch (java.io.IOException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "读取资源文件失败", exception);
    }
    return new SkillDto.ResourceView(resourceId, fileName, mime, file.getSize());
  }

  /** Removes one resource from the pending or current version. */
  @Transactional
  public void deleteResource(String id, String resourceId, String userId, boolean admin) {
    SkillRow row = require(id);
    if (!row.getOwnerId().equals(userId) && !admin) throw forbidden("只能修改自己的 SKILL");
    skills.deleteResource(resourceId);
  }

  /** Materializes every SKILL available to the user for the desktop skill provider. */
  public List<SkillDto.SyncSkill> sync(String orgId, String userId) {
    List<SkillDto.SyncSkill> result = new ArrayList<>();
    for (SkillRow row : skills.findAvailable(orgId, userId)) {
      if (row.getCurrentVersion() == null) continue;
      SkillVersionRow version = skills.findVersion(row.getId(), row.getCurrentVersion());
      if (version == null) continue;
      List<SkillDto.SyncResource> resources = skills.findResourcesWithContent(version.getId()).stream()
          .map(item -> new SkillDto.SyncResource("./" + item.getFileName(), item.getMimeType(),
              Base64.getEncoder().encodeToString(item.getContent())))
          .toList();
      result.add(new SkillDto.SyncSkill(row.getName(), row.getDisplayName(), row.getDescription(),
          row.getVisibility(), version.getVersion(), composeSkill(row, version.getContent()), resources));
    }
    return result;
  }

  /** Creates a private or public SKILL from an uploaded ZIP or SKILL.md. */
  @Transactional
  public SkillDto.Summary importSkill(String orgId, String userId, MultipartFile file, String visibility) {
    if (file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "导入文件为空");
    ImportedSkill imported = parseImport(file);
    String normalizedVisibility = visibility(visibility);
    SkillDto.Summary created = create(orgId, userId, new SkillDto.SaveRequest(
        imported.name(), imported.displayName(), imported.description(), imported.whenToUse(),
        imported.category(), normalizedVisibility, imported.body(), "从文件导入"));
    int versionNumber = created.currentVersion() != null ? created.currentVersion() : created.pendingVersion();
    SkillVersionRow version = skills.findVersion(created.id(), versionNumber);
    long total = 0;
    for (ImportedResource resource : imported.resources()) {
      total += resource.bytes().length;
      if (total > MAX_TOTAL_BYTES) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
          "资源文件总大小不能超过 100 MB");
      skills.insertResource(UUID.randomUUID().toString(), version.getId(), resource.path(),
          resource.mimeType(), resource.bytes().length, resource.bytes(), LocalDateTime.now());
    }
    return created;
  }

  private static ImportedSkill parseImport(MultipartFile file) {
    String fileName = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
    try {
      byte[] bytes = file.getBytes();
      if (fileName.endsWith(".md")) {
        String content = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
        ParsedMarkdown parsed = parseMarkdown(content);
        String fallbackName = fileName.substring(0, fileName.length() - 3);
        return toImported(parsed, fallbackName, List.of());
      }
      if (!fileName.endsWith(".zip")) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "只支持 .zip 或 .md 文件");
      }
      return parseZip(bytes);
    } catch (java.io.IOException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "读取导入文件失败", exception);
    }
  }

  private static ImportedSkill parseZip(byte[] bytes) throws java.io.IOException {
    Map<String, byte[]> entries = new LinkedHashMap<>();
    try (java.util.zip.ZipInputStream zip = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(bytes))) {
      java.util.zip.ZipEntry entry;
      while ((entry = zip.getNextEntry()) != null) {
        if (entry.isDirectory()) continue;
        String path = entry.getName().replace('\\', '/');
        if (path.startsWith("__MACOSX/") || path.endsWith(".DS_Store")) continue;
        if (path.contains("..") || path.startsWith("/")) continue;
        byte[] content = zip.readAllBytes();
        if (content.length > MAX_RESOURCE_BYTES) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
            "单个文件不能超过 20 MB");
        entries.put(path, content);
      }
    }
    String skillPath = entries.keySet().stream()
        .filter(path -> path.equals("SKILL.md") || path.endsWith("/SKILL.md"))
        .min(java.util.Comparator.comparingInt(path -> path.split("/").length))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "ZIP 中缺少 SKILL.md"));
    String root = skillPath.equals("SKILL.md") ? "" : skillPath.substring(0, skillPath.length() - "SKILL.md".length());
    ParsedMarkdown parsed = parseMarkdown(new String(entries.get(skillPath), java.nio.charset.StandardCharsets.UTF_8));
    List<ImportedResource> resources = new ArrayList<>();
    for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
      if (entry.getKey().equals(skillPath) || !entry.getKey().startsWith(root)) continue;
      String path = entry.getKey().substring(root.length());
      if (path.isEmpty() || path.contains("..")) continue;
      resources.add(new ImportedResource(path, mimeType(path), entry.getValue()));
    }
    return toImported(parsed, root.isEmpty() ? "imported-skill" : root.replaceAll("/+$", ""), resources);
  }

  private static ParsedMarkdown parseMarkdown(String raw) {
    String content = raw.startsWith("\uFEFF") ? raw.substring(1) : raw;
    Map<String, String> meta = new LinkedHashMap<>();
    String body = content.trim();
    if (content.startsWith("---")) {
      int end = content.indexOf("\n---", 3);
      if (end >= 0) {
        String front = content.substring(3, end);
        for (String line : front.split("\\R")) {
          int colon = line.indexOf(':');
          if (colon <= 0) continue;
          String key = line.substring(0, colon).trim();
          String value = line.substring(colon + 1).trim();
          if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\""))
              || (value.startsWith("'") && value.endsWith("'")))) {
            value = value.substring(1, value.length() - 1);
          }
          meta.put(key, value);
        }
        body = content.substring(end + 4).trim();
      }
    }
    return new ParsedMarkdown(meta, body);
  }

  private static ImportedSkill toImported(ParsedMarkdown parsed, String fallbackName,
      List<ImportedResource> resources) {
    String rawName = parsed.meta().getOrDefault("name", fallbackName);
    String name = rawName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    if (!name.matches("[a-z0-9]+(?:-[a-z0-9]+)*")) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SKILL.md 中的 name 不是合法的 kebab-case");
    }
    String displayName = parsed.meta().getOrDefault("displayName",
        parsed.meta().getOrDefault("title", name));
    String description = parsed.meta().getOrDefault("description", "");
    if (description.isBlank()) description = "由 " + displayName + " 导入的 SKILL";
    String whenToUse = parsed.meta().getOrDefault("whenToUse",
        parsed.meta().getOrDefault("when_to_use", ""));
    String category = parsed.meta().getOrDefault("category", "导入");
    String body = parsed.body().isBlank() ? "# " + displayName : parsed.body();
    return new ImportedSkill(name, displayName, description, whenToUse, category, body, resources);
  }

  private static String mimeType(String path) {
    String lower = path.toLowerCase(Locale.ROOT);
    if (lower.endsWith(".md")) return "text/markdown";
    if (lower.endsWith(".txt")) return "text/plain";
    if (lower.endsWith(".json")) return "application/json";
    if (lower.endsWith(".yaml") || lower.endsWith(".yml")) return "application/yaml";
    if (lower.endsWith(".csv")) return "text/csv";
    if (lower.endsWith(".pdf")) return "application/pdf";
    if (lower.endsWith(".docx")) return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    if (lower.endsWith(".xlsx")) return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    return "application/octet-stream";
  }

  private record ParsedMarkdown(Map<String, String> meta, String body) {}
  private record ImportedResource(String path, String mimeType, byte[] bytes) {}
  private record ImportedSkill(String name, String displayName, String description, String whenToUse,
      String category, String body, List<ImportedResource> resources) {}

  private static String composeSkill(SkillRow row, String body) {
    return "---\n"
        + "name: " + row.getName() + "\n"
        + "description: " + yaml(row.getDescription()) + "\n"
        + (row.getWhenToUse() == null || row.getWhenToUse().isBlank() ? "" : "whenToUse: " + yaml(row.getWhenToUse()) + "\n")
        + "---\n\n" + body + "\n";
  }

  private static String yaml(String value) {
    return '"' + value.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
  }

  private SkillDto.Summary summary(SkillRow row, String userId, boolean canReview) {
    return new SkillDto.Summary(row.getId(), row.getName(), row.getDisplayName(), row.getDescription(),
        row.getWhenToUse(), row.getCategory(), row.getVisibility(), row.getStatus(),
        row.getCurrentVersion(), row.getPendingVersion(), row.getOwnerId(),
        row.getOwnerId().equals(userId), canReview && row.getPendingVersion() != null, row.getUpdatedAt());
  }

  private SkillRow require(String id) {
    SkillRow row = skills.findById(id);
    if (row == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "SKILL 不存在");
    return row;
  }

  private static void requireVisible(SkillRow row, String userId, boolean admin) {
    if (row.getOwnerId().equals(userId) || admin) return;
    if (!"PUBLIC".equals(row.getVisibility()) || !"PUBLISHED".equals(row.getStatus())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问该 SKILL");
    }
  }

  private static String requireName(String value) {
    String name = value == null ? "" : value.trim();
    if (!name.matches("[a-z0-9]+(?:-[a-z0-9]+)*") || name.length() > MAX_NAME) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "名称必须是小写 kebab-case，最长 64 字符");
    }
    return name;
  }

  private static String requireText(String value, String label, int min, int max) {
    String text = value == null ? "" : value.trim();
    if (text.length() < min || text.length() > max) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + "长度需为 " + min + "-" + max + " 字符");
    }
    return text;
  }

  private static String optionalText(String value, int max) {
    String text = value == null ? "" : value.trim();
    if (text.length() > max) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "字段长度不能超过 " + max);
    return text;
  }

  private static String requireBody(String value) {
    String body = value == null ? "" : value.trim();
    if (body.isEmpty() || body.length() > MAX_BODY) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SKILL 指令不能为空且不能超过 100,000 字符");
    }
    return body;
  }

  private static String visibility(String value) {
    String normalized = value == null ? "" : value.trim().toUpperCase();
    if (!"PRIVATE".equals(normalized) && !"PUBLIC".equals(normalized)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "可见范围必须是 PRIVATE 或 PUBLIC");
    }
    return normalized;
  }

  private static String safeFileName(String value) {
    String name = value == null ? "" : value.replace('\\', '/');
    name = name.substring(name.lastIndexOf('/') + 1).trim();
    if (name.isEmpty() || name.contains("..") || name.length() > 255) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "资源文件名无效");
    }
    return name;
  }

  private static ResponseStatusException forbidden(String message) {
    return new ResponseStatusException(HttpStatus.FORBIDDEN, message);
  }

  private static ResponseStatusException conflict(String message) {
    return new ResponseStatusException(HttpStatus.CONFLICT, message);
  }
}
