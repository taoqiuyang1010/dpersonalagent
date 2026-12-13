package com.deepersonal.deepersonal.server.model.application;

import com.deepersonal.deepersonal.server.model.domain.ClientModel;
import com.deepersonal.deepersonal.server.model.domain.ClientModelCatalog;
import com.deepersonal.deepersonal.server.model.domain.ConnectionTestResult;
import com.deepersonal.deepersonal.server.model.domain.ModelSummary;
import com.deepersonal.deepersonal.server.model.domain.OrgModelSummary;
import com.deepersonal.deepersonal.server.model.domain.ProviderSummary;
import com.deepersonal.deepersonal.server.model.infrastructure.ModelAccessRuleMapper;
import com.deepersonal.deepersonal.server.model.infrastructure.ModelMapper;
import com.deepersonal.deepersonal.server.model.infrastructure.ModelRow;
import com.deepersonal.deepersonal.server.model.infrastructure.ProviderMapper;
import com.deepersonal.deepersonal.server.model.infrastructure.ProviderRow;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Model provider and catalog use cases. */
@Service
public class ModelAdminService {

  private static final Set<String> KINDS =
      Set.of("DEEPSEEK", "OPENAI", "AZURE_OPENAI", "ANTHROPIC", "GLM", "QWEN", "OPENAI_COMPATIBLE");
  private static final List<String> DEFAULT_CAPABILITIES = List.of("text");

  private final ProviderMapper providers;
  private final ModelMapper models;
  private final SecretCipher secretCipher;
  private final ObjectMapper objectMapper;
  private final ProviderConnectionTester connectionTester;
  private final ModelAccessService accessService;
  private final ModelAccessRuleMapper accessRules;

  /**
   * Creates the service.
   *
   * @param providers provider mapper
   * @param models model mapper
   * @param secretCipher provider-secret cipher
   * @param objectMapper JSON mapper
   * @param connectionTester provider connectivity tester
   * @param accessService model access-rule service
   */
  public ModelAdminService(
      ProviderMapper providers,
      ModelMapper models,
      SecretCipher secretCipher,
      ObjectMapper objectMapper,
      ProviderConnectionTester connectionTester,
      ModelAccessService accessService,
      ModelAccessRuleMapper accessRules) {
    this.providers = providers;
    this.models = models;
    this.secretCipher = secretCipher;
    this.objectMapper = objectMapper;
    this.connectionTester = connectionTester;
    this.accessService = accessService;
    this.accessRules = accessRules;
  }

  /**
   * Lists providers for one organization.
   *
   * @param orgId organization id
   * @return providers ordered by name
   */
  public List<ProviderSummary> listProviders(String orgId) {
    return providers.findByOrg(orgId).stream()
        .map(ModelAdminService::toProvider)
        .toList();
  }

  /**
   * Creates a provider and encrypts its API key.
   *
   * @param orgId organization id
   * @param name display name
   * @param kind provider kind
   * @param baseUrl upstream base URL
   * @param apiKey raw API key
   * @param enabled enabled flag, defaulting to true
   * @return the created provider
   */
  @Transactional
  public ProviderSummary createProvider(
      String orgId,
      String name,
      String kind,
      String baseUrl,
      String apiKey,
      Boolean enabled) {
    String normalizedKind = kind.trim().toUpperCase(Locale.ROOT);
    if (!KINDS.contains(normalizedKind)) {
      throw new InvalidProviderKindException(normalizedKind);
    }
    String normalizedName = name.trim();
    if (providers.countByOrgAndName(orgId, normalizedName) > 0) {
      throw new ModelConflictException("Provider name already exists");
    }
    Instant now = Instant.now();
    ProviderRow row = new ProviderRow();
    row.setId(UUID.randomUUID().toString());
    row.setOrgId(orgId);
    row.setKind(normalizedKind);
    row.setName(normalizedName);
    row.setBaseUrl(baseUrl.trim());
    row.setApiKeyCiphertext(secretCipher.encrypt(apiKey));
    row.setKeyVersion(1);
    row.setEnabled(enabled == null || enabled);
    row.setCreatedAt(now);
    row.setUpdatedAt(now);
    providers.insert(row);
    return toProvider(row);
  }

  /**
   * Enables or disables a provider.
   *
   * @param orgId organization id
   * @param id provider id
   * @param enabled next flag
   * @return the updated provider
   */
  @Transactional
  public ProviderSummary setProviderEnabled(String orgId, String id, boolean enabled) {
    ProviderRow row = requireProvider(orgId, id);
    providers.updateEnabled(id, enabled, Instant.now());
    row.setEnabled(enabled);
    return toProvider(row);
  }

  /**
   * Updates provider metadata and optionally rotates its API key.
   *
   * @param orgId organization id
   * @param id provider id
   * @param name display name
   * @param kind provider kind
   * @param baseUrl upstream base URL
   * @param apiKey new API key, or blank to keep the current key
   * @param enabled enabled flag, or null to keep the current flag
   * @return the updated provider
   */
  @Transactional
  public ProviderSummary updateProvider(
      String orgId,
      String id,
      String name,
      String kind,
      String baseUrl,
      String apiKey,
      Boolean enabled) {
    ProviderRow row = requireProvider(orgId, id);
    String normalizedKind = kind.trim().toUpperCase(Locale.ROOT);
    if (!KINDS.contains(normalizedKind)) {
      throw new InvalidProviderKindException(normalizedKind);
    }
    String normalizedName = name.trim();
    if (providers.countByOrgAndNameExcluding(orgId, normalizedName, id) > 0) {
      throw new ModelConflictException("Provider name already exists");
    }
    boolean nextEnabled = enabled == null ? row.isEnabled() : enabled;
    Instant now = Instant.now();
    providers.updateMetadata(id, normalizedKind, normalizedName, baseUrl.trim(), nextEnabled, now);
    row.setKind(normalizedKind);
    row.setName(normalizedName);
    row.setBaseUrl(baseUrl.trim());
    row.setEnabled(nextEnabled);
    row.setUpdatedAt(now);
    if (apiKey != null && !apiKey.isBlank()) {
      int nextVersion = row.getKeyVersion() + 1;
      providers.updateSecret(id, secretCipher.encrypt(apiKey.trim()), nextVersion, now);
      row.setKeyVersion(nextVersion);
    }
    return toProvider(row);
  }

  /**
   * Tests provider connectivity with its stored key.
   *
   * @param orgId organization id
   * @param id provider id
   * @return connectivity result
   */
  public ConnectionTestResult testProvider(String orgId, String id) {
    ProviderRow row = requireProvider(orgId, id);
    if (row.getApiKeyCiphertext() == null || row.getApiKeyCiphertext().isBlank()) {
      return new ConnectionTestResult(false, "未配置 API Key", 0);
    }
    return connectionTester.test(row, secretCipher.decrypt(row.getApiKeyCiphertext()));
  }

  /**
   * Lists models for one provider.
   *
   * @param orgId organization id
   * @param providerId provider id
   * @return models ordered by display name
   */
  public List<ModelSummary> listModels(String orgId, String providerId) {
    requireProvider(orgId, providerId);
    return models.findByProvider(providerId).stream()
        .map(this::toModel)
        .toList();
  }

  /**
   * Lists every catalog model of an organization for access-rule editing.
   *
   * <p>The result spans providers and includes disabled models, because an
   * administrator grants a model before enabling it.</p>
   *
   * @param orgId organization id
   * @return models ordered by provider then display name
   */
  public List<OrgModelSummary> listOrgModels(String orgId) {
    return models.findByOrg(orgId).stream()
        .map(row -> new OrgModelSummary(
            row.getId(),
            row.getProviderId(),
            row.getProviderName(),
            row.getDisplayName(),
            row.isEnabled()))
        .toList();
  }

  /**
   * Creates one catalog model.
   *
   * @param orgId organization id
   * @param providerId provider id
   * @param upstreamName upstream model name
   * @param displayName display name
   * @param contextWindow context window
   * @param maxOutputTokens maximum output tokens
   * @param capabilities capability tags
   * @return the created model
   */
  @Transactional
  public ModelSummary createModel(
      String orgId,
      String providerId,
      String upstreamName,
      String displayName,
      int contextWindow,
      int maxOutputTokens,
      List<String> capabilities) {
    requireProvider(orgId, providerId);
    String normalizedUpstream = upstreamName.trim();
    if (models.countByProviderAndUpstream(providerId, normalizedUpstream) > 0) {
      throw new ModelConflictException("Model already exists for this provider");
    }
    List<String> resolvedCapabilities = capabilities == null || capabilities.isEmpty()
        ? DEFAULT_CAPABILITIES
        : capabilities.stream().map(String::trim).distinct().toList();
    ModelRow row = new ModelRow();
    row.setId(UUID.randomUUID().toString());
    row.setProviderId(providerId);
    row.setUpstreamName(normalizedUpstream);
    row.setDisplayName(displayName.trim());
    row.setContextWindow(contextWindow);
    row.setMaxOutputTokens(maxOutputTokens);
    row.setCapabilities(writeCapabilities(resolvedCapabilities));
    row.setEnabled(true);
    row.setCreatedAt(Instant.now());
    models.insert(row);
    return toModel(row);
  }

  /**
   * Updates editable model catalog fields.
   *
   * @param orgId organization id
   * @param id model id
   * @param upstreamName upstream model name
   * @param displayName display name
   * @param contextWindow context window
   * @param maxOutputTokens maximum output tokens
   * @param capabilities capability tags
   * @return the updated model
   */
  @Transactional
  public ModelSummary updateModel(
      String orgId,
      String id,
      String upstreamName,
      String displayName,
      int contextWindow,
      int maxOutputTokens,
      List<String> capabilities) {
    ModelRow row = models.findById(id);
    if (row == null) throw new ModelNotFoundException("Model not found");
    requireProvider(orgId, row.getProviderId());
    String normalizedUpstream = upstreamName.trim();
    if (models.countByProviderAndUpstreamExcluding(row.getProviderId(), normalizedUpstream, id) > 0) {
      throw new ModelConflictException("Model already exists for this provider");
    }
    List<String> resolvedCapabilities = capabilities == null || capabilities.isEmpty()
        ? DEFAULT_CAPABILITIES
        : capabilities.stream().map(String::trim).distinct().toList();
    row.setUpstreamName(normalizedUpstream);
    row.setDisplayName(displayName.trim());
    row.setContextWindow(contextWindow);
    row.setMaxOutputTokens(maxOutputTokens);
    row.setCapabilities(writeCapabilities(resolvedCapabilities));
    models.update(row);
    return toModel(row);
  }

  /**
   * Soft-deletes a model and removes its access rules.
   *
   * @param orgId organization id
   * @param id model id
   */
  @Transactional
  public void deleteModel(String orgId, String id) {
    ModelRow row = models.findById(id);
    if (row == null) throw new ModelNotFoundException("Model not found");
    requireProvider(orgId, row.getProviderId());
    accessRules.deleteByModel(orgId, id);
    models.softDelete(id, Instant.now());
  }

  /**
   * Enables or disables a model.
   *
   * @param orgId organization id
   * @param id model id
   * @param enabled next flag
   * @return the updated model
   */
  @Transactional
  public ModelSummary setModelEnabled(String orgId, String id, boolean enabled) {
    ModelRow row = models.findById(id);
    if (row == null) {
      throw new ModelNotFoundException("Model not found");
    }
    requireProvider(orgId, row.getProviderId());
    models.updateEnabled(id, enabled);
    row.setEnabled(enabled);
    return toModel(row);
  }

  /**
   * Lists enabled models available to a client in an organization.
   *
   * @param orgId organization id
   * @param userId user id
   * @param roles role codes
   * @return enabled models the user holds an access rule for
   */
  public List<ClientModel> listClientModels(String orgId, String userId, List<String> roles) {
    Set<String> allowed = accessService.allowedModelIds(orgId, userId, roles);
    return models.findEnabledByOrg(orgId).stream()
        .filter(row -> allowed.contains(row.getId()))
        .map(row -> new ClientModel(
            row.getId(),
            row.getProviderName(),
            row.getDisplayName(),
            row.getContextWindow(),
            row.getMaxOutputTokens(),
            readCapabilities(row.getCapabilities())))
        .toList();
  }

  /**
   * Returns a versioned catalog for client cache validation.
   *
   * <p>The version changes whenever the visible model set or any exposed model field changes.
   * It deliberately excludes provider credentials and upstream URLs, which do not affect the
   * client catalog.</p>
   *
   * @param orgId organization id
   * @param userId user id
   * @param roles role codes
   * @return catalog version and visible models
   */
  public ClientModelCatalog clientModelCatalog(String orgId, String userId, List<String> roles) {
    List<ClientModel> catalog = listClientModels(orgId, userId, roles);
    StringBuilder canonical = new StringBuilder();
    catalog.stream()
        .sorted(Comparator.comparing(ClientModel::id))
        .forEach(model -> canonical
            .append(model.id()).append('\u0000')
            .append(model.providerName()).append('\u0000')
            .append(model.displayName()).append('\u0000')
            .append(model.contextWindow()).append('\u0000')
            .append(model.maxOutputTokens()).append('\u0000')
            .append(String.join(",", model.capabilities())).append('\n'));
    return new ClientModelCatalog(digest(canonical.toString()), catalog);
  }

  private static String digest(String value) {
    try {
      return HexFormat.of().formatHex(
          MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException error) {
      throw new IllegalStateException("SHA-256 is unavailable", error);
    }
  }

  private ProviderRow requireProvider(String orgId, String id) {
    ProviderRow row = providers.findById(id);
    if (row == null || !row.getOrgId().equals(orgId)) {
      throw new ModelNotFoundException("Provider not found");
    }
    return row;
  }

  private static ProviderSummary toProvider(ProviderRow row) {
    return new ProviderSummary(
        row.getId(),
        row.getOrgId(),
        row.getKind(),
        row.getName(),
        row.getBaseUrl(),
        row.isEnabled(),
        row.getApiKeyCiphertext() != null && !row.getApiKeyCiphertext().isBlank(),
        row.getCreatedAt());
  }

  private ModelSummary toModel(ModelRow row) {
    return new ModelSummary(
        row.getId(),
        row.getProviderId(),
        row.getUpstreamName(),
        row.getDisplayName(),
        row.getContextWindow(),
        row.getMaxOutputTokens(),
        readCapabilities(row.getCapabilities()),
        row.isEnabled(),
        row.getCreatedAt());
  }

  private String writeCapabilities(List<String> capabilities) {
    try {
      return objectMapper.writeValueAsString(capabilities);
    } catch (Exception error) {
      throw new IllegalStateException("Unable to serialize capabilities", error);
    }
  }

  private List<String> readCapabilities(String json) {
    try {
      return objectMapper.readValue(json, new TypeReference<List<String>>() {
      });
    } catch (Exception error) {
      throw new IllegalStateException("Unable to read model capabilities", error);
    }
  }
}
