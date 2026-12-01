package com.deepersonal.deepersonal.server.knowledge.application;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/** Stores original knowledge documents on the server filesystem. */
@Component
public class KnowledgeStorage {

  private final Path root;

  /**
   * Creates the storage.
   *
   * @param root configured root directory
   */
  public KnowledgeStorage(@Value("${knowledge.storage-root:./data/knowledge}") String root) {
    this.root = Path.of(root).toAbsolutePath().normalize();
  }

  /**
   * Saves one uploaded file under an opaque document id.
   *
   * @param orgId organization id
   * @param documentId document id
   * @param fileName original file name
   * @param file upload
   * @return relative storage key
   */
  public String save(String orgId, String documentId, String fileName, MultipartFile file) {
    String extension = extension(fileName);
    String key = orgId + "/" + documentId + (extension.isEmpty() ? "" : "." + extension);
    Path target = root.resolve(key).normalize();
    if (!target.startsWith(root)) throw new IllegalArgumentException("非法存储路径");
    try {
      Files.createDirectories(target.getParent());
      try (InputStream input = file.getInputStream()) {
        Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
      }
      return key;
    } catch (IOException error) {
      throw new IllegalStateException("保存文件失败", error);
    }
  }

  /**
   * Resolves a storage key to a local path.
   *
   * @param key relative key
   * @return absolute path
   */
  public Path resolve(String key) {
    Path target = root.resolve(key).normalize();
    if (!target.startsWith(root)) throw new IllegalArgumentException("非法存储路径");
    return target;
  }

  /**
   * Removes a stored file when present.
   *
   * @param key relative key
   */
  public void delete(String key) {
    try { Files.deleteIfExists(resolve(key)); } catch (IOException ignored) { /* best effort */ }
  }

  /**
   * Returns the lowercase extension.
   *
   * @param fileName file name
   * @return extension without dot
   */
  public static String extension(String fileName) {
    int index = fileName == null ? -1 : fileName.lastIndexOf('.');
    return index < 0 ? "" : fileName.substring(index + 1).toLowerCase();
  }

  /**
   * Creates a safe new document id.
   *
   * @return uuid
   */
  public static String newId() {
    return UUID.randomUUID().toString();
  }
}
