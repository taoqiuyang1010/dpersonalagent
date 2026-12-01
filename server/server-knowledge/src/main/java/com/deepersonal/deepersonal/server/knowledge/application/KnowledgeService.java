package com.deepersonal.deepersonal.server.knowledge.application;

import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeBase;
import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeBaseView;
import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeDocumentView;
import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeDownload;
import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeUser;
import com.deepersonal.deepersonal.server.knowledge.infrastructure.KnowledgeBaseRow;
import com.deepersonal.deepersonal.server.knowledge.infrastructure.KnowledgeDocumentRow;
import com.deepersonal.deepersonal.server.knowledge.infrastructure.KnowledgeMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** Knowledge base and document use cases. */
@Service
public class KnowledgeService {

  private static final long MAX_BYTES = 100L * 1024 * 1024;
  private static final Set<String> ALLOWED = Set.of(
      "pdf", "doc", "docx", "xls", "xlsx", "csv", "ppt", "pptx", "txt", "md", "html", "json",
      "png", "jpg", "jpeg", "webp");

  private final KnowledgeMapper mapper;
  private final KnowledgeAccess access;
  private final KnowledgeStorage storage;
  private final KnowledgeIngestionService ingestion;

  /**
   * Creates the service.
   *
   * @param mapper persistence
   * @param access permission resolver
   * @param storage document storage
   * @param ingestion parser
   */
  public KnowledgeService(
      KnowledgeMapper mapper,
      KnowledgeAccess access,
      KnowledgeStorage storage,
      KnowledgeIngestionService ingestion) {
    this.mapper = mapper;
    this.access = access;
    this.storage = storage;
    this.ingestion = ingestion;
  }

  /**
   * Lists readable knowledge bases.
   *
   * @param orgId organization id
   * @param userId user id
   * @param visibility optional scope filter
   * @param query optional name/description search
   * @return readable bases
   */
  public List<KnowledgeBaseView> listBases(String orgId, String userId, String visibility, String query) {
    KnowledgeUser user = access.actor(orgId, userId);
    String normalizedVisibility = normalize(visibility);
    String term = normalize(query);
    return mapper.findBases(orgId).stream()
        .map(row -> toBase(row))
        .filter(base -> access.canRead(user, base))
        .filter(base -> normalizedVisibility == null || base.visibility().equals(normalizedVisibility))
        .filter(base -> term == null || base.name().toLowerCase().contains(term.toLowerCase())
            || (base.description() != null && base.description().toLowerCase().contains(term.toLowerCase())))
        .map(base -> toView(base, access.canWrite(user, base)))
        .toList();
  }

  /**
   * Creates a knowledge base owned by the caller.
   *
   * @param orgId organization id
   * @param userId user id
   * @param name name
   * @param description description
   * @param visibility sharing scope
   * @return created base
   */
  @Transactional
  public KnowledgeBaseView createBase(String orgId, String userId, String name, String description, String visibility) {
    KnowledgeUser user = access.actor(orgId, userId);
    String normalizedName = requireName(name);
    String normalizedVisibility = requireVisibility(visibility);
    boolean duplicate = mapper.findBases(orgId).stream()
        .anyMatch(row -> row.getOwnerId().equals(userId) && row.getName().equalsIgnoreCase(normalizedName));
    if (duplicate) throw conflict("已存在同名知识库");
    String id = KnowledgeStorage.newId();
    mapper.insertBase(id, orgId, user.departmentId(), userId, normalizedName, normalize(description), normalizedVisibility, Instant.now());
    return toView(toBase(requireBase(orgId, id)), true);
  }

  /**
   * Updates a readable, writable base.
   *
   * @param orgId organization id
   * @param userId user id
   * @param id base id
   * @param name name
   * @param description description
   * @param visibility sharing scope
   * @return updated base
   */
  @Transactional
  public KnowledgeBaseView updateBase(String orgId, String userId, String id, String name, String description, String visibility) {
    KnowledgeUser user = access.actor(orgId, userId);
    KnowledgeBase base = toBase(requireBase(orgId, id));
    requireWrite(user, base);
    String normalizedName = requireName(name);
    boolean duplicate = mapper.findBases(orgId).stream()
        .anyMatch(row -> !row.getId().equals(id) && row.getOwnerId().equals(userId) && row.getName().equalsIgnoreCase(normalizedName));
    if (duplicate) throw conflict("已存在同名知识库");
    mapper.updateBase(orgId, id, normalizedName, normalize(description), requireVisibility(visibility), Instant.now());
    return toView(toBase(requireBase(orgId, id)), true);
  }

  /**
   * Soft-deletes a writable base and its documents.
   *
   * @param orgId organization id
   * @param userId user id
   * @param id base id
   */
  @Transactional
  public void deleteBase(String orgId, String userId, String id) {
    KnowledgeUser user = access.actor(orgId, userId);
    KnowledgeBase base = toBase(requireBase(orgId, id));
    requireWrite(user, base);
    for (KnowledgeDocumentRow row : mapper.findDocuments(id)) {
      storage.delete(row.getStorageKey());
    }
    mapper.deleteBaseDocuments(id, Instant.now());
    mapper.deleteBase(orgId, id, Instant.now());
  }

  /**
   * Lists documents in a readable base.
   *
   * @param orgId organization id
   * @param userId user id
   * @param baseId base id
   * @param query optional file name query
   * @param type optional document type filter
   * @param status optional parse state
   * @return documents
   */
  public List<KnowledgeDocumentView> listDocuments(
      String orgId, String userId, String baseId, String query, String type, String status) {
    KnowledgeUser user = access.actor(orgId, userId);
    KnowledgeBase base = toBase(requireBase(orgId, baseId));
    requireRead(user, base);
    String term = normalize(query);
    String normalizedType = normalize(type);
    String normalizedStatus = normalize(status);
    return mapper.findDocuments(baseId).stream()
        .filter(row -> term == null || row.getFileName().toLowerCase().contains(term.toLowerCase()))
        .filter(row -> normalizedType == null || matchesType(row.getFileName(), normalizedType))
        .filter(row -> normalizedStatus == null || row.getStatus().equals(normalizedStatus))
        .map(KnowledgeService::toDocumentView)
        .toList();
  }

  /**
   * Stores and starts parsing one uploaded document.
   *
   * @param orgId organization id
   * @param userId user id
   * @param baseId base id
   * @param file uploaded file
   * @return created document
   */
  public KnowledgeDocumentView upload(String orgId, String userId, String baseId, MultipartFile file) {
    KnowledgeUser user = access.actor(orgId, userId);
    KnowledgeBase base = toBase(requireBase(orgId, baseId));
    requireWrite(user, base);
    if (file == null || file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择文件");
    if (file.getSize() > MAX_BYTES) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "单个文件不能超过 100 MB");
    String fileName = safeFileName(file.getOriginalFilename());
    String extension = KnowledgeStorage.extension(fileName);
    if (!ALLOWED.contains(extension)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不支持的文件格式：" + extension);
    String documentId = KnowledgeStorage.newId();
    String key = storage.save(orgId, documentId, fileName, file);
    mapper.insertDocument(documentId, baseId, orgId, userId, fileName,
        file.getContentType() == null ? "application/octet-stream" : file.getContentType(),
        file.getSize(), key, Instant.now());
    KnowledgeDocumentRow row = requireDocument(baseId, documentId);
    ingestion.start(row);
    return toDocumentView(row);
  }

  /**
   * Restarts parsing for a writable base document.
   *
   * @param orgId organization id
   * @param userId user id
   * @param baseId base id
   * @param documentId document id
   * @return document in parsing state
   */
  public KnowledgeDocumentView reparse(String orgId, String userId, String baseId, String documentId) {
    KnowledgeUser user = access.actor(orgId, userId);
    KnowledgeBase base = toBase(requireBase(orgId, baseId));
    requireWrite(user, base);
    KnowledgeDocumentRow row = requireDocument(baseId, documentId);
    mapper.deleteChunks(documentId);
    mapper.updateDocumentState(documentId, "PARSING", 0, null, Instant.now());
    ingestion.start(row);
    return toDocumentView(requireDocument(baseId, documentId));
  }

  /**
   * Soft-deletes one document.
   *
   * @param orgId organization id
   * @param userId user id
   * @param baseId base id
   * @param documentId document id
   */
  public void deleteDocument(String orgId, String userId, String baseId, String documentId) {
    KnowledgeUser user = access.actor(orgId, userId);
    KnowledgeBase base = toBase(requireBase(orgId, baseId));
    requireWrite(user, base);
    KnowledgeDocumentRow row = requireDocument(baseId, documentId);
    mapper.deleteDocument(baseId, documentId, Instant.now());
    storage.delete(row.getStorageKey());
  }

  /**
   * Resolves a downloadable document path.
   *
   * @param orgId organization id
   * @param userId user id
   * @param baseId base id
   * @param documentId document id
   * @return local file path
   */
  public KnowledgeDownload download(String orgId, String userId, String baseId, String documentId) {
    KnowledgeUser user = access.actor(orgId, userId);
    KnowledgeBase base = toBase(requireBase(orgId, baseId));
    requireRead(user, base);
    KnowledgeDocumentRow row = requireDocument(baseId, documentId);
    Path path = storage.resolve(row.getStorageKey());
    if (!Files.exists(path)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "原文件不存在");
    return new KnowledgeDownload(path, row.getFileName());
  }

  private KnowledgeBaseRow requireBase(String orgId, String id) {
    KnowledgeBaseRow row = mapper.findBase(orgId, id);
    if (row == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "知识库不存在");
    return row;
  }

  private KnowledgeDocumentRow requireDocument(String baseId, String id) {
    KnowledgeDocumentRow row = mapper.findDocument(id);
    if (row == null || !row.getKnowledgeBaseId().equals(baseId) || "DELETED".equals(row.getStatus())) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文档不存在");
    }
    return row;
  }

  private void requireRead(KnowledgeUser user, KnowledgeBase base) {
    if (!access.canRead(user, base)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问该知识库");
  }

  private void requireWrite(KnowledgeUser user, KnowledgeBase base) {
    if (!access.canWrite(user, base)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权修改该知识库");
  }

  private static KnowledgeBase toBase(KnowledgeBaseRow row) {
    return new KnowledgeBase(row.getId(), row.getOrgId(), row.getDepartmentId(), row.getOwnerId(),
        row.getOwnerName(), row.getDepartmentName(), row.getName(), row.getDescription(),
        row.getVisibility(), row.getStatus(), row.getDocumentCount() == null ? 0 : row.getDocumentCount(),
        row.getUpdatedAt());
  }

  private static KnowledgeBaseView toView(KnowledgeBase base, boolean canEdit) {
    return new KnowledgeBaseView(base.id(), base.name(), base.description(), base.visibility(),
        base.ownerId(), base.ownerName(), base.departmentId(), base.departmentName(),
        base.documentCount(), canEdit, base.updatedAt());
  }

  private static KnowledgeDocumentView toDocumentView(KnowledgeDocumentRow row) {
    return new KnowledgeDocumentView(row.getId(), row.getKnowledgeBaseId(), row.getFileName(),
        row.getMimeType(), row.getSizeBytes() == null ? 0 : row.getSizeBytes(), row.getStatus(),
        row.getChunkCount() == null ? 0 : row.getChunkCount(), row.getFailureReason(),
        row.getUploadedBy(), row.getUploaderName(), row.getCreatedAt(), row.getUpdatedAt());
  }

  private static boolean matchesType(String fileName, String type) {
    String extension = KnowledgeStorage.extension(fileName);
    return switch (type) {
      case "DOCUMENT" -> Set.of("pdf", "doc", "docx", "md", "txt", "html").contains(extension);
      case "SHEET" -> Set.of("xls", "xlsx", "csv").contains(extension);
      case "SLIDE" -> Set.of("ppt", "pptx").contains(extension);
      case "IMAGE" -> Set.of("png", "jpg", "jpeg", "webp").contains(extension);
      default -> true;
    };
  }

  private static String requireName(String name) {
    String normalized = normalize(name);
    if (normalized == null || normalized.length() < 2 || normalized.length() > 100) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "知识库名称需要 2-100 个字符");
    }
    return normalized;
  }

  private static String requireVisibility(String visibility) {
    String normalized = normalize(visibility);
    if (normalized == null || !Set.of("PRIVATE", "DEPARTMENT", "ORGANIZATION", "PUBLIC").contains(normalized)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "共享范围无效");
    }
    return normalized;
  }

  private static String safeFileName(String name) {
    String normalized = name == null ? "document" : Path.of(name).getFileName().toString();
    return normalized.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
  }

  private static String normalize(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }

  private static ResponseStatusException conflict(String message) {
    return new ResponseStatusException(HttpStatus.CONFLICT, message);
  }
}
