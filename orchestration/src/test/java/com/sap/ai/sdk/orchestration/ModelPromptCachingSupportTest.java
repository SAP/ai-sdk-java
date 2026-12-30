package com.sap.ai.sdk.orchestration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ModelPromptCachingSupportTest {

  @Test
  void forModelPassesThroughCacheControlForUnknownModel() {
    final var unknownModelName = "unknownModel";
    final var config = ModelPromptCachingSupport.forModel(unknownModelName);

    assertThat(config).isNotEqualTo(ModelPromptCachingSupport.noCaching());
    assertThat(config.getMaxCheckpointsPerRequest()).isEqualTo(Integer.MAX_VALUE);
    assertThat(config.supportsTTLValue("5m")).isTrue();
    assertThat(config.supportsTTLValue("1h")).isTrue();
    assertThat(config.supportsTTLValue("anything")).isTrue();
  }

  @Test
  void forModelReturnsKnownConfigCorrectly() {
    final var knownModelName = OrchestrationAiModel.CLAUDE_4_6_SONNET.getName();

    assertThat(ModelPromptCachingSupport.forModel(knownModelName))
        .isEqualTo(ModelPromptCachingSupport.forModel(OrchestrationAiModel.CLAUDE_4_6_SONNET));
  }
}
