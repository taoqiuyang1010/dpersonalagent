package com.deepersonal.deepersonal.server.model.api;

import com.deepersonal.deepersonal.server.model.application.ModelAdminService;
import com.deepersonal.deepersonal.server.model.domain.ClientModel;
import com.deepersonal.deepersonal.server.model.domain.ClientModelCatalog;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Client model catalog endpoint. */
@RestController
@RequestMapping("/api/v1/client")
public class ClientModelController {

  private static final String CATALOG_VERSION_HEADER = "X-Model-Catalog-Version";
  private static final String CACHE_CONTROL = "private, no-cache";

  private final ModelAdminService modelAdminService;

  /**
   * Creates the controller.
   *
   * @param modelAdminService model service
   */
  public ClientModelController(ModelAdminService modelAdminService) {
    this.modelAdminService = modelAdminService;
  }

  /**
   * Lists enabled models for the authenticated user's organization.
   *
   * <p>The ETag changes with the visible catalog; callers may send it back to receive 304.</p>
   *
   * @param jwt authenticated client token
   * @param ifNoneMatch optional previous ETag
   * @return enabled models with cache validators
   */
  @GetMapping("/models")
  public ResponseEntity<List<ClientModel>> models(
      @AuthenticationPrincipal Jwt jwt,
      @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch) {
    ClientModelCatalog catalog = catalog(jwt);
    if (matches(ifNoneMatch, catalog.version())) {
      return notModified(catalog.version());
    }
    return ResponseEntity.ok()
        .header(HttpHeaders.ETAG, etag(catalog.version()))
        .header(CATALOG_VERSION_HEADER, catalog.version())
        .header(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL)
        .body(catalog.models());
  }

  /**
   * Returns the versioned client catalog as one object.
   *
   * <p>New clients should use this endpoint so the version and models are read atomically.</p>
   *
   * @param jwt authenticated client token
   * @param ifNoneMatch optional previous ETag
   * @return catalog version and visible models
   */
  @GetMapping("/model-catalog")
  public ResponseEntity<ClientModelCatalog> modelCatalog(
      @AuthenticationPrincipal Jwt jwt,
      @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch) {
    ClientModelCatalog catalog = catalog(jwt);
    if (matches(ifNoneMatch, catalog.version())) {
      return notModified(catalog.version());
    }
    return ResponseEntity.ok()
        .header(HttpHeaders.ETAG, etag(catalog.version()))
        .header(CATALOG_VERSION_HEADER, catalog.version())
        .header(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL)
        .body(catalog);
  }

  private ClientModelCatalog catalog(Jwt jwt) {
    return modelAdminService.clientModelCatalog(
        jwt.getClaimAsString("org_id"),
        jwt.getSubject(),
        jwt.getClaimAsStringList("roles"));
  }

  private static boolean matches(String ifNoneMatch, String version) {
    if (ifNoneMatch == null) {
      return false;
    }
    String expected = etag(version);
    for (String candidate : ifNoneMatch.split(",")) {
      String value = candidate.trim();
      if (value.equals("*") || value.equals(expected) || value.equals(version)) {
        return true;
      }
    }
    return false;
  }

  private static String etag(String version) {
    return '"' + version + '"';
  }

  private static <T> ResponseEntity<T> notModified(String version) {
    return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
        .header(HttpHeaders.ETAG, etag(version))
        .header(CATALOG_VERSION_HEADER, version)
        .header(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL)
        .build();
  }
}
