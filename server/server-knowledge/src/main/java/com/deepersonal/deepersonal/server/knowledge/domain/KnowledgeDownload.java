package com.deepersonal.deepersonal.server.knowledge.domain;

import java.nio.file.Path;

/**
 * Original file download target.
 *
 * @param path stored path
 * @param fileName original file name
 */
public record KnowledgeDownload(Path path, String fileName) {
}
