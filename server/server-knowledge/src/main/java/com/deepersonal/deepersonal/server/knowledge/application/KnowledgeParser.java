package com.deepersonal.deepersonal.server.knowledge.application;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

/** Extracts plain text from supported knowledge documents. */
@Component
public class KnowledgeParser {

  private static final Pattern XML = Pattern.compile("<[^>]+>");
  private static final Pattern SPACES = Pattern.compile("[ \\t\\x0B\\f\\r]+");

  /**
   * Extracts searchable text.
   *
   * @param path stored file
   * @param extension lowercase extension
   * @return extracted text, possibly empty for images
   * @throws IOException when the file cannot be read or parsed
   */
  public String extract(Path path, String extension) throws IOException {
    return switch (extension) {
      case "txt", "md", "csv", "json", "html" -> normalize(Files.readString(path, StandardCharsets.UTF_8));
      case "pdf" -> pdf(path);
      case "docx", "xlsx", "pptx" -> officeXml(path);
      case "png", "jpg", "jpeg", "webp" -> "";
      default -> throw new IOException("暂不支持解析该文件类型");
    };
  }

  private static String pdf(Path path) throws IOException {
    try (var document = Loader.loadPDF(path.toFile())) {
      return normalize(new PDFTextStripper().getText(document));
    }
  }

  private static String officeXml(Path path) throws IOException {
    StringBuilder text = new StringBuilder();
    try (ZipFile zip = new ZipFile(path.toFile())) {
      Enumeration<? extends ZipEntry> entries = zip.entries();
      while (entries.hasMoreElements()) {
        ZipEntry entry = entries.nextElement();
        String name = entry.getName().replace('\\', '/');
        if (!name.endsWith(".xml")) continue;
        boolean content = name.equals("word/document.xml")
            || name.equals("xl/sharedStrings.xml")
            || name.startsWith("xl/worksheets/")
            || name.startsWith("ppt/slides/");
        if (!content) continue;
        try (InputStream input = zip.getInputStream(entry)) {
          text.append(decode(readAll(input))).append('\n');
        }
      }
    }
    return normalize(text.toString());
  }

  private static String readAll(InputStream input) throws IOException {
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    input.transferTo(output);
    return output.toString(StandardCharsets.UTF_8);
  }

  private static String decode(String xml) {
    return xml.replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
        .replace("&quot;", "\"").replace("&apos;", "'");
  }

  private static String normalize(String value) {
    String withoutTags = XML.matcher(value).replaceAll(" ").replace('\u0000', ' ');
    return SPACES.matcher(withoutTags).replaceAll(" ").trim();
  }
}
