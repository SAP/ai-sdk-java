package com.sap.ai.sdk.tabular.orchestration;

import static com.sap.ai.sdk.tabular.orchestration.generated.model.TFMEnum.SAP_RPT_1_6;
import static com.sap.ai.sdk.tabular.orchestration.generated.model.TaskTypeEnum.CLASSIFICATION;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.sap.ai.sdk.core.JacksonConfiguration;
import com.sap.ai.sdk.tabular.orchestration.generated.model.ContextSelectionConfig;
import com.sap.ai.sdk.tabular.orchestration.generated.model.ContextSelectionStrategyEnum;
import com.sap.ai.sdk.tabular.orchestration.generated.model.ModelRpt16;
import com.sap.ai.sdk.tabular.orchestration.generated.model.PredictRequest;
import com.sap.ai.sdk.tabular.orchestration.generated.model.PredictionConfig;
import com.sap.ai.sdk.tabular.orchestration.generated.model.PredictionsInnerValueAnyOfInner;
import com.sap.ai.sdk.tabular.orchestration.generated.model.RPT1Metadata;
import com.sap.ai.sdk.tabular.orchestration.generated.model.RPT1P6Response;
import com.sap.ai.sdk.tabular.orchestration.generated.model.SamplingRandomConfig;
import com.sap.ai.sdk.tabular.orchestration.generated.model.TargetColumn;
import com.sap.cloud.sdk.cloudplatform.connectivity.ApacheHttpClient5Accessor;
import com.sap.cloud.sdk.cloudplatform.connectivity.ApacheHttpClient5Cache;
import com.sap.cloud.sdk.cloudplatform.connectivity.DefaultHttpDestination;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@WireMockTest
public class TabularOrchestrationUnitTest {
  private static TabularOrchestrationClient client;

  static final String scenarioConfigName = "product-prediction-scenario-lowercase";

  @BeforeEach
  void setup(final WireMockRuntimeInfo server) {
    val base = DefaultHttpDestination.builder(server.getHttpBaseUrl()).build();
    client = new TabularOrchestrationClient().withPredictDestination(base);

    ApacheHttpClient5Accessor.setHttpClientCache(ApacheHttpClient5Cache.DISABLED);
  }

  @Test
  void testPredict() {
    val request = buildRequest();

    final RPT1P6Response response = client.predict(request);
    assertThat(response.getId()).isEqualTo("9fa6efeb-42d0-4b00-a37a-f7b74921677a");

    final RPT1Metadata metadata = response.getMetadata();
    assertThat(metadata.getNumColumns()).isEqualTo(5);
    assertThat(metadata.getNumRows()).isEqualTo(9);
    assertThat(metadata.getNumPredictions()).isEqualTo(3);
    assertThat(metadata.getNumQueryRows()).isEqualTo(3);

    final List<Map<String, Object>> predictions = response.getPredictions();
    assertThat(predictions).hasSize(3);

    @SuppressWarnings("unchecked")
    final List<Map<String, Object>> firstPredictionObject =
        (List<Map<String, Object>>) predictions.get(0).get("salesgroup");
    assertThat(firstPredictionObject).hasSize(1);
    PredictionsInnerValueAnyOfInner firstPrediction =
        JacksonConfiguration.getDefaultObjectMapper()
            .convertValue(firstPredictionObject.get(0), PredictionsInnerValueAnyOfInner.class);
    assertThat(firstPrediction.getConfidence()).isEqualTo(BigDecimal.valueOf(1.0));
    assertThat(firstPrediction.getConfidenceInterval()).isNull();
    assertThat(firstPrediction.getPrediction()).isEqualTo("Electronics");

    @SuppressWarnings("unchecked")
    final List<Map<String, Object>> secondPrediction =
        (List<Map<String, Object>>) predictions.get(1).get("salesgroup");
    assertThat(secondPrediction.get(0).get("prediction")).isEqualTo("Electronics");

    @SuppressWarnings("unchecked")
    final List<Map<String, Object>> thirdPrediction =
        (List<Map<String, Object>>) predictions.get(2).get("salesgroup");
    assertThat(thirdPrediction.get(0).get("prediction")).isEqualTo("Furniture");

    /*assertThat(response.getStatus().getCode()).isEqualTo(0);
    assertThat(response.getStatus().getMessage()).isEqualTo("ok");*/
  }

  @Test
  void testPredictWithResourceGroup() {
    final RPT1P6Response response = client.predict(buildRequest(), "some-resource-group");
    assertThat(response.getId()).isEqualTo("9fa6efeb-42d0-4b00-a37a-f7b74921677a");
    assertThat(response.getMetadata().getNumColumns()).isEqualTo(5);
    assertThat(response.getPredictions()).hasSize(3);
  }

  private static PredictRequest buildRequest() {
    return PredictRequest.create()
        .modelName(SAP_RPT_1_6)
        .predictionConfig(
            PredictionConfig.create()
                .targetColumns(TargetColumn.create().name("salesgroup").taskType(CLASSIFICATION)))
        .scenarioConfigName(scenarioConfigName)
        .contextSelectionConfig(
            ContextSelectionConfig.create()
                .strategyConfig(SamplingRandomConfig.create().deterministic(true))
                .strategy(ContextSelectionStrategyEnum.RANDOM)
                .indexColumn("product")
                .numRows(3))
        .rows(
            List.of(
                Map.of(
                    "product", "Desktop Computer",
                    "price", 921.5,
                    "date", "2024-12-02",
                    "id", "42",
                    "salesgroup", "[PREDICT]"),
                Map.of(
                    "product", "Macbook",
                    "price", 1220.99,
                    "date", "2026-01-31",
                    "id", "99",
                    "salesgroup", "[PREDICT]"),
                Map.of(
                    "product", "Office Desk",
                    "price", 750.5,
                    "date", "2024-12-05",
                    "id", "689",
                    "salesgroup", "[PREDICT]")))
        .contextRows(
            List.of(
                Map.of(
                    "product", "Desktop Computer",
                    "price", 921.5,
                    "date", "2024-12-02",
                    "id", "42",
                    "salesgroup", "Electronics"),
                Map.of(
                    "product", "Macbook",
                    "price", 1220.99,
                    "date", "2026-01-31",
                    "id", "99",
                    "salesgroup", "Electronics"),
                Map.of(
                    "product", "Office Desk",
                    "price", 750.5,
                    "date", "2024-12-05",
                    "id", "689",
                    "salesgroup", "Furniture")))
        .modelConfig(ModelRpt16.create());
  }
}
