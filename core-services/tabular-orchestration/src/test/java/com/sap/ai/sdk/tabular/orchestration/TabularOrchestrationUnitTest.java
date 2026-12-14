package com.sap.ai.sdk.tabular.orchestration;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.sap.ai.sdk.tabular.orchestration.generated.model.TFMEnum.SAP_RPT_1_6;
import static com.sap.ai.sdk.tabular.orchestration.generated.model.TaskTypeEnum.CLASSIFICATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.sap.ai.sdk.core.AiCoreService;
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
import com.sap.cloud.sdk.cloudplatform.connectivity.Header;
import com.sap.cloud.sdk.services.openapi.apache.core.OpenApiRequestException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@WireMockTest
public class TabularOrchestrationUnitTest {
  private TabularOrchestrationClient client;

  static final String scenarioConfigName = "product-prediction-scenario-lowercase";

  @BeforeEach
  void setup(final WireMockRuntimeInfo server) {
    val base =
        DefaultHttpDestination.builder(server.getHttpBaseUrl())
            .property("URL.headers.AI-Resource-Group", "test-resource-group")
            .headers(List.of(new Header("x-destination-header", "destination-value")))
            .build();
    client = new TabularOrchestrationClient(base);

    ApacheHttpClient5Accessor.setHttpClientCache(ApacheHttpClient5Cache.DISABLED);
    // Cloud SDK bug
    stubFor(head(anyUrl()).willReturn(ok().withHeader("x-csrf-token", "test-token")));
  }

  private PredictRequest createRequest() {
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

  @Test
  void testPredict() {
    final RPT1P6Response response = client.predictRpt16(createRequest());
    assertThat(response.getId()).isEqualTo("c594aeef-e3b5-4c91-93b1-b52b8e856b71");

    final RPT1Metadata metadata = response.getMetadata();
    assertThat(metadata.getNumColumns()).isEqualTo(5);
    assertThat(metadata.getNumRows()).isEqualTo(9);
    assertThat(metadata.getNumPredictions()).isEqualTo(3);
    assertThat(metadata.getNumQueryRows()).isEqualTo(3);

    final List<Map<String, Object>> predictions = response.getPredictions();
    assertThat(predictions).hasSize(3);

    final List<PredictionsInnerValueAnyOfInner> firstPredictions =
        TabularOrchestrationClient.getPredictions(response, 0, "salesgroup");
    assertThat(firstPredictions).hasSize(1);

    final PredictionsInnerValueAnyOfInner firstPrediction = firstPredictions.get(0);
    assertThat(firstPrediction.getConfidence()).isEqualTo(BigDecimal.valueOf(1.0));
    assertThat(firstPrediction.getConfidenceInterval()).isNull();
    assertThat(firstPrediction.getPrediction()).isEqualTo("Electronics");

    final PredictionsInnerValueAnyOfInner secondPrediction =
        TabularOrchestrationClient.getPredictions(response, 1, "salesgroup").get(0);
    assertThat(secondPrediction.getPrediction()).isEqualTo("Electronics");

    final PredictionsInnerValueAnyOfInner thirdPrediction =
        TabularOrchestrationClient.getPredictions(response, 2, "salesgroup").get(0);
    assertThat(thirdPrediction.getPrediction()).isEqualTo("Furniture");

    assertThat(response.getStatus().getCode()).isEqualTo(0);
    assertThat(response.getStatus().getMessage()).isEqualTo("ok");
    assertThat(response.getExplanations()).isNull();

    verify(
        postRequestedFor(urlEqualTo("/predict"))
            .withHeader("AI-Resource-Group", equalTo("test-resource-group"))
            .withHeader("x-destination-header", equalTo("destination-value"))
            .withHeader("Accept", equalTo("application/json"))
            .withHeader("Content-Type", containing("application/json")));
    assertThat(findAll(postRequestedFor(urlEqualTo("/predict"))))
        .singleElement()
        .satisfies(request ->
            assertThat(request.getHeaders().getHeader("AI-Resource-Group").values())
                .containsExactly("test-resource-group"));
  }

  @Test
  void testCustomHeaders() {
    val customClient =
        client.withHeader("x-first-header", "first").withHeader("x-second-header", "second");
    assertThat(customClient.predictRpt16(createRequest()).getPredictions()).hasSize(3);
    verify(
        postRequestedFor(urlEqualTo("/predict"))
            .withHeader("x-first-header", equalTo("first"))
            .withHeader("x-second-header", equalTo("second"))
            .withHeader("x-destination-header", equalTo("destination-value"))
            .withHeader("AI-Resource-Group", equalTo("test-resource-group")));

    client.predictRpt16(createRequest());
    verify(
        postRequestedFor(urlEqualTo("/predict"))
            .withHeader("x-first-header", absent())
            .withHeader("x-second-header", absent()));
  }

  @Test
  void testResourceGroupSelection(final WireMockRuntimeInfo server) {
    stubFor(
        get(urlPathEqualTo("/v2/lm/deployments"))
            .willReturn(
                okJson(
                    """
                    {"count":1,"resources":[
                      {"id":"tabular","scenarioId":"tabular-orchestration","status":"RUNNING"}
                    ]}
                    """)));
    stubFor(
        post(urlEqualTo("/v2/inference/deployments/tabular/predict"))
            .willReturn(okJson("{\"id\":\"prediction\",\"predictions\":[]}")));
    val service =
        new AiCoreService()
            .withBaseDestination(
                DefaultHttpDestination.builder(server.getHttpBaseUrl() + "/v2/").build());
    val defaultClient = new TabularOrchestrationClient(service);
    val customClient =
        defaultClient
            .withHeader("x-first-header", "first")
            .prediction("custom-group")
            .withHeader("x-custom", "value");

    verify(0, getRequestedFor(urlPathEqualTo("/v2/lm/deployments")));
    verify(0, postRequestedFor(anyUrl()));

    assertThat(customClient.predictRpt16(createRequest()).getId()).isEqualTo("prediction");
    assertThat(defaultClient.predictRpt16(createRequest()).getId()).isEqualTo("prediction");
    assertThat(customClient.prediction().predictRpt16(createRequest()).getId())
        .isEqualTo("prediction");

    verify(
        getRequestedFor(urlPathEqualTo("/v2/lm/deployments"))
            .withHeader("AI-Resource-Group", equalTo("custom-group")));
    verify(
        getRequestedFor(urlPathEqualTo("/v2/lm/deployments"))
            .withHeader("AI-Resource-Group", equalTo("default")));
    verify(
        1,
        postRequestedFor(urlEqualTo("/v2/inference/deployments/tabular/predict"))
            .withHeader("AI-Resource-Group", equalTo("custom-group"))
            .withHeader("x-first-header", equalTo("first"))
            .withHeader("x-custom", equalTo("value")));
    verify(
        2,
        postRequestedFor(urlEqualTo("/v2/inference/deployments/tabular/predict"))
            .withHeader("AI-Resource-Group", equalTo("default")));
  }

  @Test
  void testMissingRequest() {
    assertThatExceptionOfType(OpenApiRequestException.class)
        .isThrownBy(() -> client.predictRpt16(null))
        .withMessageContaining("predictRequest")
        .satisfies(exception -> assertThat(exception.statusCode()).isEqualTo(400));
    verify(0, postRequestedFor(anyUrl()));
  }

  @Test
  void testPredictionFailure() {
    stubFor(post(urlEqualTo("/predict")).willReturn(aResponse().withStatus(503)));
    assertThatExceptionOfType(OpenApiRequestException.class)
        .isThrownBy(() -> client.predictRpt16(createRequest()))
        .withStackTraceContaining("503");
  }
}
