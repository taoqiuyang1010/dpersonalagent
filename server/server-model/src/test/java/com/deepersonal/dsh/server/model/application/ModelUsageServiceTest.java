package com.deepersonal.deepersonal.server.model.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.deepersonal.deepersonal.server.model.domain.TokenUsage;
import com.deepersonal.deepersonal.server.model.infrastructure.ModelUsageMapper;
import org.junit.jupiter.api.Test;

class ModelUsageServiceTest {

  private final ModelUsageMapper mapper = mock(ModelUsageMapper.class);
  private final ModelUsageService service = new ModelUsageService(mapper);

  @Test
  void readsTotalTokens() {
    when(mapper.findTotalTokens("o1", "u1", "m1")).thenReturn(42L);

    assertEquals(42L, service.totalTokens("o1", "u1", "m1"));
  }

  @Test
  void recordsUsage() {
    service.record("o1", "u1", "m1", new TokenUsage(2, 3, 5));

    verify(mapper).add("o1", "u1", "m1", 2, 3, 5);
  }

  @Test
  void recordsZeroWhenUsageIsMissing() {
    service.record("o1", "u1", "m1", null);

    verify(mapper).add("o1", "u1", "m1", 0, 0, 0);
  }
}
