package com.sap.ai.sdk.app.controllers;

import static org.assertj.core.api.Assertions.assertThat;

import com.sap.ai.sdk.core.model.AiModelBaseData;
import com.sap.ai.sdk.core.model.AiModelVersion;
import com.sap.ai.sdk.foundationmodels.anthropic.AnthropicModel;
import com.sap.ai.sdk.foundationmodels.openai.OpenAiModel;
import com.sap.ai.sdk.foundationmodels.rpt.RptModel;
import com.sap.ai.sdk.foundationmodels.tabpfn.TabPfnModel;
import com.sap.ai.sdk.orchestration.OrchestrationAiModel;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import lombok.val;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ScenarioTest {

  @Test
  @DisplayName(
      "Declared OpenAI models must be superset of our AI Core account's available OpenAI models")
  @SneakyThrows
  void openAiModelAvailability() {

    // Gather AI Core's list of available OpenAI models
    val aiModelList = new ScenarioController().getModels().getResources();

    val servedDeprecatedModels = Set.of("o1", "o3-mini", "gpt-4o-mini", "text-embedding-ada-002");

    val internalOnlyModels =
        Set.of("gpt-6.3-astra-dev-preview", "gpt-6.2-astra-dev-preview", "gpt-6.2-sol-dev-preview");

    val availableOpenAiModels =
        aiModelList.stream()
            .filter(model -> model.getExecutableId().equals("azure-openai"))
            .filter(model -> !internalOnlyModels.contains(model.getModel()))
            .filter(aiModelBaseData -> !servedDeprecatedModels.contains(aiModelBaseData.getModel()))
            .collect(
                () -> new HashMap<String, Boolean>(),
                (list, model) -> list.put(model.getModel(), isDeprecated(model)),
                HashMap::putAll);

    // Gather our declared OpenAI models
    Field[] declaredFields = OpenAiModel.class.getFields();

    // get the models from the OpenAiModel class
    HashMap<String, Boolean> declaredOpenAiModelList = new HashMap<>();
    for (Field field : declaredFields) {
      if (field.getType().equals(OpenAiModel.class)) {
        declaredOpenAiModelList.put(
            ((OpenAiModel) field.get(null)).name(), field.isAnnotationPresent(Deprecated.class));
      }
    }

    // Assert that the declared OpenAI models match the expected list
    assertThat(declaredOpenAiModelList.keySet()).containsAll(availableOpenAiModels.keySet());

    SoftAssertions softly = new SoftAssertions();
    for (val model : availableOpenAiModels.entrySet()) {
      Boolean declaredDeprecated = declaredOpenAiModelList.get(model.getKey());
      softly
          .assertThat(declaredDeprecated)
          .withFailMessage(
              "%s is deprecated:%s on AI Core but deprecated:%s in AI SDK",
              model.getKey(), model.getValue(), declaredDeprecated)
          .isEqualTo(model.getValue());
    }
    softly.assertAll();
  }

  @Test
  @DisplayName(
      "Declared Orchestration models must be superset of our AI Core account's available Orchestration models")
  @SneakyThrows
  void orchestrationAiModelAvailability() {

    // Gather AI Core's list of available Orchestration models
    val aiModelList = new ScenarioController().getModels().getResources();

    val internalOnlyModels =
        Set.of(
            "abap-codestral",
            "abap-starcoder2-7b",
            "qwen3.8-27b-dev-preview",
            "nova-core",
            "gpt-6.3-astra-dev-preview",
            "gpt-6.2-sol-dev-preview",
            "gpt-6.2-astra-dev-preview");

    val servedDeprecatedModels =
        Set.of(
            "mistralai--mistral-small-instruct",
            "anthropic--claude-4-sonnet",
            "gpt-4o-mini",
            "o1",
            "anthropic--claude-3-haiku",
            "mistralai--mistral-large-instruct",
            "o3-mini");

    val availableOrchestrationModels =
        aiModelList.stream()
            .filter(model ->
                model.getAllowedScenarios().stream()
                    .anyMatch(scenario -> scenario.getScenarioId().equals("orchestration")))
            .filter(model -> !model.getModel().contains("embed"))
            .filter(model -> !internalOnlyModels.contains(model.getModel()))
            .filter(model -> !servedDeprecatedModels.contains(model.getModel()))
            .collect(
                () -> new HashMap<String, Boolean>(),
                (list, model) -> list.put(model.getModel(), isDeprecated(model)),
                HashMap::putAll);

    // Gather our declared Orchestration models
    Field[] declaredFields = OrchestrationAiModel.class.getFields();

    // get the models from the OrchestrationAiModel class
    HashMap<String, Boolean> declaredOrchestrationModelList = new HashMap<>();
    for (Field field : declaredFields) {
      if (field.getType().equals(OrchestrationAiModel.class)) {
        declaredOrchestrationModelList.put(
            ((OrchestrationAiModel) field.get(null)).getName(),
            field.isAnnotationPresent(Deprecated.class));
      }
    }

    // Gather models that are available but NOT allowed for orchestration scenario
    val nonOrchestrationModels =
        aiModelList.stream()
            .filter(model ->
                model.getAllowedScenarios().stream()
                    .noneMatch(scenario -> scenario.getScenarioId().equals("orchestration")))
            .map(AiModelBaseData::getModel)
            .collect(Collectors.toSet());
    // intersect of both sets
    val surplusModels =
        declaredOrchestrationModelList.keySet().stream()
            .filter(nonOrchestrationModels::contains)
            .collect(Collectors.toSet());

    // Assert that the declared Orchestration models match the expected list
    assertThat(declaredOrchestrationModelList.keySet())
        .containsAll(availableOrchestrationModels.keySet());

    // Assert that models not available for orchestration are not declared in OrchestrationAiModel
    assertThat(declaredOrchestrationModelList.keySet())
        .withFailMessage(
            "Declared Orchestration models should not contain models that are not available for orchestration: %s",
            surplusModels)
        .doesNotContainAnyElementsOf(nonOrchestrationModels);

    SoftAssertions softly = new SoftAssertions();
    for (val model : availableOrchestrationModels.entrySet()) {
      Boolean declaredDeprecated = declaredOrchestrationModelList.get(model.getKey());
      softly
          .assertThat(declaredDeprecated)
          .withFailMessage(
              "%s is deprecated:%s on AI Core but deprecated:%s in AI SDK",
              model.getKey(), model.getValue(), declaredDeprecated)
          .isEqualTo(model.getValue());
    }
    softly.assertAll();
  }

  @Test
  @DisplayName("Declared RPT models must be superset of our AI Core account's available RPT models")
  @SneakyThrows
  void rptModelAvailability() {

    // Gather AI Core's list of available RPT models
    val aiModelList = new ScenarioController().getModels().getResources();

    val internalOnlyModels = Set.of("sap-rpt-1.1-preview", "sap-rpt-ts", "sap-rpt-decisions");

    val availableRptModels =
        aiModelList.stream()
            .filter(model -> model.getModel().contains("rpt"))
            .filter(model -> !internalOnlyModels.contains(model.getModel()))
            .collect(
                () -> new HashMap<String, Boolean>(),
                (list, model) -> list.put(model.getModel(), isDeprecated(model)),
                HashMap::putAll);

    // Gather our declared RPT models
    Field[] declaredFields = RptModel.class.getFields();

    // get the models from the OpenAiModel class
    HashMap<String, Boolean> declaredRptModelList = new HashMap<>();
    for (Field field : declaredFields) {
      if (field.getType().equals(RptModel.class)) {
        declaredRptModelList.put(
            ((RptModel) field.get(null)).name(), field.isAnnotationPresent(Deprecated.class));
      }
    }

    // Assert that the declared RPT models match the expected list
    assertThat(declaredRptModelList.keySet()).containsAll(availableRptModels.keySet());

    SoftAssertions softly = new SoftAssertions();
    for (val model : availableRptModels.entrySet()) {
      Boolean declaredDeprecated = declaredRptModelList.get(model.getKey());
      softly
          .assertThat(declaredDeprecated)
          .withFailMessage(
              "%s is deprecated:%s on AI Core but deprecated:%s in AI SDK",
              model.getKey(), model.getValue(), declaredDeprecated)
          .isEqualTo(model.getValue());
    }
    softly.assertAll();
  }

  @Test
  @DisplayName(
      "Declared Anthropic models must be superset of our AI Core account's available Anthropic models")
  @SneakyThrows
  void anthropicModelAvailability() {

    // Gather AI Core's list of available Anthropic models
    val aiModelList = new ScenarioController().getModels().getResources();

    val availableAnthropicModels =
        aiModelList.stream()
            .filter(model -> model.getModel().contains("anthropic"))
            .collect(
                () -> new HashMap<String, Boolean>(),
                (list, model) -> list.put(model.getModel(), isDeprecated(model)),
                HashMap::putAll);

    // Gather our declared Anthropic models
    Field[] declaredFields = AnthropicModel.class.getFields();

    // get the models from the AnthropicModel class
    HashMap<String, Boolean> declaredAnthropicModelList = new HashMap<>();
    for (Field field : declaredFields) {
      if (field.getType().equals(AnthropicModel.class)) {
        declaredAnthropicModelList.put(
            ((AnthropicModel) field.get(null)).name(), field.isAnnotationPresent(Deprecated.class));
      }
    }

    // Assert that the declared Anthropic models match the expected list
    assertThat(declaredAnthropicModelList.keySet()).containsAll(availableAnthropicModels.keySet());

    SoftAssertions softly = new SoftAssertions();
    for (val model : availableAnthropicModels.entrySet()) {
      Boolean declaredDeprecated = declaredAnthropicModelList.get(model.getKey());
      softly
          .assertThat(declaredDeprecated)
          .withFailMessage(
              "%s is deprecated:%s on AI Core but deprecated:%s in AI SDK",
              model.getKey(), model.getValue(), declaredDeprecated)
          .isEqualTo(model.getValue());
    }
    softly.assertAll();
  }

  @Test
  @DisplayName(
      "Declared TabPFN models must be superset of our AI Core account's available TabPFN models")
  @SneakyThrows
  void tabPfnModelAvailability() {

    // Gather AI Core's list of available TabPFN models
    val aiModelList = new ScenarioController().getModels().getResources();

    val availableTabPfnModels =
        aiModelList.stream()
            .filter(model -> model.getModel().contains("tabpfn"))
            .collect(
                () -> new HashMap<String, Boolean>(),
                (list, model) -> list.put(model.getModel(), isDeprecated(model)),
                HashMap::putAll);

    // Gather our declared TabPFN models
    Field[] declaredFields = TabPfnModel.class.getFields();

    HashMap<String, Boolean> declaredTabPfnModelList = new HashMap<>();
    for (Field field : declaredFields) {
      if (field.getType().equals(TabPfnModel.class)) {
        declaredTabPfnModelList.put(
            ((TabPfnModel) field.get(null)).name(), field.isAnnotationPresent(Deprecated.class));
      }
    }

    // Assert that the declared TabPFN models are a superset of what AI Core serves
    assertThat(declaredTabPfnModelList.keySet()).containsAll(availableTabPfnModels.keySet());

    SoftAssertions softly = new SoftAssertions();
    for (val model : availableTabPfnModels.entrySet()) {
      Boolean declaredDeprecated = declaredTabPfnModelList.get(model.getKey());
      softly
          .assertThat(declaredDeprecated)
          .withFailMessage(
              "%s is deprecated:%s on AI Core but deprecated:%s in AI SDK",
              model.getKey(), model.getValue(), declaredDeprecated)
          .isEqualTo(model.getValue());
    }
    softly.assertAll();
  }

  private static boolean isDeprecated(AiModelBaseData model) {
    Optional<AiModelVersion> version =
        model.getVersions().stream().filter(AiModelVersion::isIsLatest).findFirst();
    if (version.isEmpty()) {
      throw new RuntimeException();
    }
    return version.get().isDeprecated();
  }
}
