package com.deepersonal.deepersonal.server.model.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.deepersonal.deepersonal.server.model.infrastructure.AccessRuleRow;
import com.deepersonal.deepersonal.server.model.infrastructure.ModelAccessRuleMapper;
import com.deepersonal.deepersonal.server.model.infrastructure.ModelMapper;
import com.deepersonal.deepersonal.server.model.infrastructure.ProviderMapper;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ModelAccessServiceTest {

  private final ModelAccessRuleMapper rules = mock(ModelAccessRuleMapper.class);
  private final ModelMapper models = mock(ModelMapper.class);
  private final ProviderMapper providers = mock(ProviderMapper.class);
  private final ModelAccessService service = new ModelAccessService(rules, models, providers);

  @Test
  void noRulesGrantNothing() {
    when(rules.findEnabledByOrg("o1")).thenReturn(List.of());

    assertTrue(service.allowedModelIds("o1", "u1", List.of("USER")).isEmpty());
  }

  @Test
  void filtersByUserAndRole() {
    when(rules.findEnabledByOrg("o1")).thenReturn(List.of(
        rule("m1", "USER", "u1"),
        rule("m2", "ROLE", "USER"),
        rule("m3", "USER", "u2")));

    Set<String> allowed = service.allowedModelIds("o1", "u1", List.of("USER"));

    assertEquals(Set.of("m1", "m2"), allowed);
  }

  @Test
  void effectiveQuotaPicksSmallestMatchingQuota() {
    AccessRuleRow userRule = rule("m1", "USER", "u1");
    userRule.setTokenQuota(100L);
    AccessRuleRow roleRule = rule("m1", "ROLE", "USER");
    roleRule.setTokenQuota(50L);
    AccessRuleRow noQuota = rule("m1", "USER", "u2");
    when(rules.findEnabledByOrg("o1")).thenReturn(List.of(userRule, roleRule, noQuota));

    assertEquals(50L, service.effectiveQuota("o1", "u1", List.of("USER"), "m1"));
  }

  @Test
  void rejectsInvalidSubjectType() {
    assertThrows(InvalidAccessRuleException.class,
        () -> service.createRule("o1", "m1", "GROUP", "g1", null));
  }

  private static AccessRuleRow rule(String modelId, String subjectType, String subjectId) {
    AccessRuleRow row = new AccessRuleRow();
    row.setModelId(modelId);
    row.setSubjectType(subjectType);
    row.setSubjectId(subjectId);
    row.setEnabled(true);
    return row;
  }
}
