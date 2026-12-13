package com.deepersonal.deepersonal.server.model.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.deepersonal.deepersonal.server.model.domain.ProviderSummary;
import com.deepersonal.deepersonal.server.model.infrastructure.ModelAccessRuleMapper;
import com.deepersonal.deepersonal.server.model.infrastructure.ModelMapper;
import com.deepersonal.deepersonal.server.model.infrastructure.ModelRow;
import com.deepersonal.deepersonal.server.model.infrastructure.ProviderMapper;
import com.deepersonal.deepersonal.server.model.infrastructure.ProviderRow;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

class ModelAdminServiceTest {

  private final ProviderMapper providers = mock(ProviderMapper.class);
  private final ModelMapper models = mock(ModelMapper.class);
  private final SecretCipher cipher = mock(SecretCipher.class);
  private final ProviderConnectionTester connectionTester = mock(ProviderConnectionTester.class);
  private final ModelAccessService accessService = mock(ModelAccessService.class);
  private final ModelAccessRuleMapper accessRules = mock(ModelAccessRuleMapper.class);
  private final ModelAdminService service =
      new ModelAdminService(providers, models, cipher, new ObjectMapper(), connectionTester, accessService, accessRules);

  @Test
  void createsProviderWithEncryptedSecret() {
    when(providers.countByOrgAndName("o1", "DeepSeek")).thenReturn(0L);
    when(cipher.encrypt("sk-test")).thenReturn("cipher-text");

    ProviderSummary result = service.createProvider(
        "o1", "DeepSeek", "deepseek", "https://api.deepseek.com", "sk-test", true);

    assertTrue(result.hasApiKey());
    ArgumentCaptor<ProviderRow> captor = ArgumentCaptor.forClass(ProviderRow.class);
    verify(providers).insert(captor.capture());
    assertEquals("cipher-text", captor.getValue().getApiKeyCiphertext());
    assertEquals("DEEPSEEK", captor.getValue().getKind());
  }

  @Test
  void rejectsUnknownProviderKind() {
    assertThrows(InvalidProviderKindException.class,
        () -> service.createProvider("o1", "X", "NOPE", "https://x", "k", true));
  }

  @Test
  void rotatesProviderKey() {
    ProviderRow existing = new ProviderRow();
    existing.setId("p1");
    existing.setOrgId("o1");
    existing.setKind("DEEPSEEK");
    existing.setName("DeepSeek");
    existing.setBaseUrl("https://api.deepseek.com");
    existing.setApiKeyCiphertext("old-cipher");
    existing.setKeyVersion(1);
    existing.setEnabled(true);
    when(providers.findById("p1")).thenReturn(existing);
    when(providers.countByOrgAndNameExcluding("o1", "DeepSeek", "p1")).thenReturn(0L);
    when(cipher.encrypt("new-key")).thenReturn("new-cipher");

    var result = service.updateProvider(
        "o1", "p1", "DeepSeek", "DEEPSEEK", "https://api.deepseek.com", "new-key", true);

    assertTrue(result.hasApiKey());
    verify(providers).updateSecret(eq("p1"), eq("new-cipher"), eq(2), any());
  }

  @Test
  void mapsClientModelsWithProviderAndCapabilities() {
    ModelRow row = new ModelRow();
    row.setId("m1");
    row.setProviderName("DeepSeek");
    row.setDisplayName("DeepSeek Chat");
    row.setContextWindow(131072);
    row.setMaxOutputTokens(8192);
    row.setCapabilities("[\"text\",\"tools\"]");
    when(models.findEnabledByOrg(anyString())).thenReturn(List.of(row));
    when(accessService.allowedModelIds("o1", "u1", List.of("USER"))).thenReturn(Set.of("m1"));

    var result = service.listClientModels("o1", "u1", List.of("USER"));

    assertEquals(1, result.size());
    assertEquals("DeepSeek", result.get(0).providerName());
    assertEquals(List.of("text", "tools"), result.get(0).capabilities());
  }

  @Test
  void hidesClientModelsWithoutAnAccessRule() {
    ModelRow granted = new ModelRow();
    granted.setId("m1");
    granted.setDisplayName("Granted");
    granted.setCapabilities("[\"text\"]");
    ModelRow ungranted = new ModelRow();
    ungranted.setId("m2");
    ungranted.setDisplayName("Ungranted");
    ungranted.setCapabilities("[\"text\"]");
    when(models.findEnabledByOrg(anyString())).thenReturn(List.of(granted, ungranted));
    when(accessService.allowedModelIds("o1", "u1", List.of("USER"))).thenReturn(Set.of("m1"));

    var result = service.listClientModels("o1", "u1", List.of("USER"));

    assertEquals(1, result.size());
    assertEquals("m1", result.get(0).id());
  }

  @Test
  void listsOrganizationModelsForAccessRuleEditing() {
    ModelRow row = new ModelRow();
    row.setId("m1");
    row.setProviderId("p1");
    row.setProviderName("DeepSeek");
    row.setDisplayName("DeepSeek Chat");
    row.setEnabled(false);
    when(models.findByOrg("o1")).thenReturn(List.of(row));

    var result = service.listOrgModels("o1");

    assertEquals(1, result.size());
    assertEquals("DeepSeek", result.get(0).providerName());
    assertFalse(result.get(0).enabled());
  }

  @Test
  void rejectsDuplicateModel() {
    ProviderRow provider = new ProviderRow();
    provider.setId("p1");
    provider.setOrgId("o1");
    when(providers.findById("p1")).thenReturn(provider);
    when(models.countByProviderAndUpstream("p1", "deepseek-chat")).thenReturn(1L);

    assertThrows(ModelConflictException.class,
        () -> service.createModel("o1", "p1", "deepseek-chat", "Chat", 100, 10, List.of("text")));
  }
}
