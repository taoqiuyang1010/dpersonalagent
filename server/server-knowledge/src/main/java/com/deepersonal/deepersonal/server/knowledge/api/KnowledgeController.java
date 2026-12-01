package com.deepersonal.deepersonal.server.knowledge.api;

import com.deepersonal.deepersonal.server.knowledge.application.KnowledgeSearchService;
import com.deepersonal.deepersonal.server.knowledge.application.KnowledgeService;
import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeBaseView;
import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeDocumentView;
import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeDownload;
import com.deepersonal.deepersonal.server.knowledge.domain.KnowledgeSearchHit;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Authenticated knowledge base API for the user workspace. */
@RestController
@RequestMapping("/api/v1/knowledge")
public class KnowledgeController {

  private final KnowledgeService knowledge;
  private final KnowledgeSearchService search;

  /**
   * Creates the controller.
   *
   * @param knowledge knowledge service
   * @param search knowledge search service
   */
  public KnowledgeController(KnowledgeService knowledge, KnowledgeSearchService search) {
    this.knowledge = knowledge;
    this.search = search;
  }

  /**
   * Searches accessible knowledge for chat grounding.
   *
   * @param request search payload
   * @param jwt authenticated user
   * @return matching chunks
   */
  @PostMapping("/search")
  public List<KnowledgeSearchHit> search(
      @Valid @RequestBody KnowledgeSearchRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return search.search(org(jwt), subject(jwt), request.query(), request.topK());
  }

  /**
   * Lists readable bases.
   *
   * @param visibility optional scope filter
   * @param query optional search
   * @param jwt authenticated user
   * @return bases
   */
  @GetMapping("/bases")
  public List<KnowledgeBaseView> bases(
      @RequestParam(required = false) String visibility,
      @RequestParam(required = false) String query,
      @AuthenticationPrincipal Jwt jwt) {
    return knowledge.listBases(org(jwt), subject(jwt), visibility, query);
  }

  /**
   * Creates a knowledge base.
   *
   * @param request payload
   * @param jwt authenticated user
   * @return created base
   */
  @PostMapping("/bases")
  @ResponseStatus(HttpStatus.CREATED)
  public KnowledgeBaseView create(
      @Valid @RequestBody KnowledgeBaseRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return knowledge.createBase(org(jwt), subject(jwt), request.name(), request.description(), request.visibility());
  }

  /**
   * Updates a knowledge base.
   *
   * @param id base id
   * @param request payload
   * @param jwt authenticated user
   * @return updated base
   */
  @PutMapping("/bases/{id}")
  public KnowledgeBaseView update(
      @PathVariable String id,
      @Valid @RequestBody KnowledgeBaseRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    return knowledge.updateBase(org(jwt), subject(jwt), id, request.name(), request.description(), request.visibility());
  }

  /**
   * Deletes a knowledge base.
   *
   * @param id base id
   * @param jwt authenticated user
   */
  @DeleteMapping("/bases/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
    knowledge.deleteBase(org(jwt), subject(jwt), id);
  }

  /**
   * Lists documents in a base.
   *
   * @param id base id
   * @param query optional file name search
   * @param type optional document type
   * @param status optional parse state
   * @param jwt authenticated user
   * @return documents
   */
  @GetMapping("/bases/{id}/documents")
  public List<KnowledgeDocumentView> documents(
      @PathVariable String id,
      @RequestParam(required = false) String query,
      @RequestParam(required = false) String type,
      @RequestParam(required = false) String status,
      @AuthenticationPrincipal Jwt jwt) {
    return knowledge.listDocuments(org(jwt), subject(jwt), id, query, type, status);
  }

  /**
   * Uploads and starts parsing one document.
   *
   * @param id base id
   * @param file upload
   * @param jwt authenticated user
   * @return document
   */
  @PostMapping(value = "/bases/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public KnowledgeDocumentView upload(
      @PathVariable String id,
      @RequestPart("file") MultipartFile file,
      @AuthenticationPrincipal Jwt jwt) {
    return knowledge.upload(org(jwt), subject(jwt), id, file);
  }

  /**
   * Restarts document parsing.
   *
   * @param id base id
   * @param documentId document id
   * @param jwt authenticated user
   * @return document
   */
  @PostMapping("/bases/{id}/documents/{documentId}/reparse")
  public KnowledgeDocumentView reparse(
      @PathVariable String id,
      @PathVariable String documentId,
      @AuthenticationPrincipal Jwt jwt) {
    return knowledge.reparse(org(jwt), subject(jwt), id, documentId);
  }

  /**
   * Deletes a document.
   *
   * @param id base id
   * @param documentId document id
   * @param jwt authenticated user
   */
  @DeleteMapping("/bases/{id}/documents/{documentId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteDocument(
      @PathVariable String id,
      @PathVariable String documentId,
      @AuthenticationPrincipal Jwt jwt) {
    knowledge.deleteDocument(org(jwt), subject(jwt), id, documentId);
  }

  /**
   * Downloads the original document.
   *
   * @param id base id
   * @param documentId document id
   * @param jwt authenticated user
   * @return original file
   */
  @GetMapping("/bases/{id}/documents/{documentId}/download")
  public ResponseEntity<Resource> download(
      @PathVariable String id,
      @PathVariable String documentId,
      @AuthenticationPrincipal Jwt jwt) {
    KnowledgeDownload download = knowledge.download(org(jwt), subject(jwt), id, documentId);
    FileSystemResource resource = new FileSystemResource(download.path());
    HttpHeaders headers = new HttpHeaders();
    headers.setContentDisposition(ContentDisposition.attachment()
        .filename(download.fileName(), StandardCharsets.UTF_8).build());
    headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
    return ResponseEntity.ok().headers(headers).body(resource);
  }

  private static String org(Jwt jwt) {
    return jwt.getClaimAsString("org_id");
  }

  private static String subject(Jwt jwt) {
    return jwt.getSubject();
  }
}
