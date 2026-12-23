package com.sap.ai.sdk.foundationmodels.tabpfn;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.badRequest;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.sap.ai.sdk.core.common.ClientException;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictResponse;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictResponsePrediction;
import com.sap.cloud.sdk.cloudplatform.connectivity.ApacheHttpClient5Accessor;
import com.sap.cloud.sdk.cloudplatform.connectivity.ApacheHttpClient5Cache;
import com.sap.cloud.sdk.cloudplatform.connectivity.DefaultHttpDestination;
import java.util.List;
import org.apache.hc.client5.http.classic.HttpClient;
import org.apache.hc.core5.http.io.HttpClientResponseHandler;
import org.apache.hc.core5.http.message.BasicClassicHttpResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@WireMockTest
class TabPfnClientTest {

  private TabPfnClient client;

  @BeforeEach
  void setup(final WireMockRuntimeInfo server) {
    final var destination = DefaultHttpDestination.builder(server.getHttpBaseUrl()).build();
    client = TabPfnClient.forDestination(destination);
    ApacheHttpClient5Accessor.setHttpClientCache(ApacheHttpClient5Cache.DISABLED);
  }

  @AfterEach
  void reset() {
    ApacheHttpClient5Accessor.setHttpClientCache(null);
    ApacheHttpClient5Accessor.setHttpClientFactory(null);
  }

  private static List<?> predictionValues(final PredictResponse response) {
    final var prediction = response.getPrediction();
    if (prediction instanceof PredictResponsePrediction.ListOfObjects lof) {
      return lof.values();
    } else if (prediction instanceof PredictResponsePrediction.ListOfListOfObjects lol) {
      return lol.values();
    }
    throw new IllegalStateException("Unexpected prediction type: " + prediction);
  }

  @Test
  void testTabPfnModels() {
    assertThat(TabPfnModel.TABPFN_35_PLUS.name()).isEqualTo("tabpfn-3.5-plus");
    assertThat(TabPfnModel.TABPFN_35_PLUS.version()).isNull();

    final var withVersion = TabPfnModel.TABPFN_35_PLUS.withVersion("3.5");
    assertThat(withVersion.name()).isEqualTo("tabpfn-3.5-plus");
    assertThat(withVersion.version()).isEqualTo("3.5");
  }

  @Test
  void testClassify() {
    stubFor(
        post(urlPathEqualTo("/predict"))
            .willReturn(
                aResponse()
                    .withBodyFile("classifyResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var xTrain =
        List.of(List.of((Object) 1.0, 2.0), List.of((Object) 3.0, 4.0), List.of((Object) 5.0, 6.0));
    final var yTrain = List.of((Object) 0, 1, 2);
    final var xTest =
        List.of(List.of((Object) 1.5, 2.5), List.of((Object) 3.5, 4.5), List.of((Object) 5.5, 6.5));

    final var response = client.classifier().predict(xTrain, yTrain, xTest);

    assertThat(predictionValues(response)).hasSize(3);
    assertThat(predictionValues(response).get(0)).isEqualTo(1);
    assertThat(response.getCustomField("model_id")).isNull();
  }

  @Test
  void testClassifyRequestBody() {
    stubFor(
        post(urlPathEqualTo("/predict"))
            .willReturn(
                aResponse()
                    .withBodyFile("classifyResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var xTrain = List.of(List.of((Object) 1.0, 2.0));
    final var yTrain = List.of((Object) 0);
    final var xTest = List.of(List.of((Object) 1.5, 2.5));

    client.classifier().predict(xTrain, yTrain, xTest);

    verify(
        postRequestedFor(urlPathEqualTo("/predict"))
            .withHeader("Content-Type", containing("application/json"))
            .withRequestBody(
                equalToJson(
                    """
                    {
                      "task_config": {
                        "task": "classification",
                        "tabpfn_config": {},
                        "predict_params": { "output_type": "preds" }
                      },
                      "X_train": [[1.0, 2.0]],
                      "y_train": [0],
                      "X_test": [[1.5, 2.5]]
                    }
                    """,
                    true,
                    true)));
  }

  @Test
  void testClassifyProba() {
    stubFor(
        post(urlPathEqualTo("/predict"))
            .willReturn(
                aResponse()
                    .withBodyFile("classifyProbaResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var xTrain = List.of(List.of((Object) 1.0, 2.0), List.of((Object) 3.0, 4.0));
    final var yTrain = List.of((Object) 0, 1);
    final var xTest = List.of(List.of((Object) 1.5, 2.5));

    final var response = client.classifier().predictProbabilities(xTrain, yTrain, xTest);

    assertThat(predictionValues(response)).hasSize(3);
  }

  @Test
  void testRegress() {
    stubFor(
        post(urlPathEqualTo("/predict"))
            .willReturn(
                aResponse()
                    .withBodyFile("regressResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var xTrain = List.of(List.of((Object) 1.0), List.of((Object) 2.0), List.of((Object) 3.0));
    final var yTrain = List.of((Number) 1.5, 2.5, 3.5);
    final var xTest = List.of(List.of((Object) 1.2), List.of((Object) 2.2), List.of((Object) 3.2));

    final var response = client.regressor().predict(xTrain, yTrain, xTest);

    assertThat(predictionValues(response)).hasSize(3);
    assertThat(response.getCustomField("model_id")).isNull();
  }

  @Test
  void testRegressRequestBody() {
    stubFor(
        post(urlPathEqualTo("/predict"))
            .willReturn(
                aResponse()
                    .withBodyFile("regressResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var xTrain = List.of(List.of((Object) 1.0));
    final var yTrain = List.of((Number) 2.5);
    final var xTest = List.of(List.of((Object) 1.1));

    client.regressor().predict(xTrain, yTrain, xTest);

    verify(
        postRequestedFor(urlPathEqualTo("/predict"))
            .withRequestBody(
                equalToJson(
                    """
                    {
                      "task_config": {
                        "task": "regression",
                        "tabpfn_config": {},
                        "predict_params": { "output_type": "mean" }
                      },
                      "X_train": [[1.0]],
                      "y_train": [2.5],
                      "X_test": [[1.1]]
                    }
                    """,
                    true,
                    true)));
  }

  @Test
  void testCachedModelReturned() {
    stubFor(
        post(urlPathEqualTo("/predict"))
            .willReturn(
                aResponse()
                    .withBodyFile("cachedModelResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var xTrain = List.of(List.of((Object) 1.0));
    final var yTrain = List.of((Number) 2.5);
    final var xTest = List.of(List.of((Object) 1.1));

    final var response =
        client.regressor().fitMode(TabPfnFitMode.FIT_WITH_CACHE).predict(xTrain, yTrain, xTest);

    assertThat(response.getCustomField("model_id")).isEqualTo("cached-model-abc123");
  }

  @Test
  void testCachedModelContext() {
    stubFor(
        post(urlPathEqualTo("/predict"))
            .willReturn(
                aResponse()
                    .withBodyFile("regressResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var xTest = List.of(List.of((Object) 1.1));

    client.regressor().predictWithCachedModel("my-model-id", xTest);

    verify(
        postRequestedFor(urlPathEqualTo("/predict"))
            .withRequestBody(
                equalToJson(
                    """
                    {
                      "task_config": {
                        "task": "regression",
                        "tabpfn_config": {},
                        "predict_params": { "output_type": "mean" }
                      },
                      "context": { "model_id": "my-model-id" },
                      "X_test": [[1.1]]
                    }
                    """,
                    true,
                    true)));
  }

  @Test
  void testErrorHandling() {
    stubFor(
        post(anyUrl())
            .willReturn(
                badRequest()
                    .withBody("{\"error\": \"invalid input\"}")
                    .withHeader("Content-Type", "application/json")));

    final var xTrain = List.of(List.of((Object) 1.0));
    final var yTrain = List.of((Object) 0);
    final var xTest = List.of(List.of((Object) 1.5));

    assertThatThrownBy(() -> client.classifier().predict(xTrain, yTrain, xTest))
        .isInstanceOf(ClientException.class)
        .hasMessageContaining("400");
  }

  @Test
  void testServerError() {
    stubFor(post(anyUrl()).willReturn(serverError()));

    final var xTrain = List.of(List.of((Object) 1.0));
    final var yTrain = List.of((Object) 0);
    final var xTest = List.of(List.of((Object) 1.5));

    assertThatThrownBy(() -> client.classifier().predict(xTrain, yTrain, xTest))
        .isInstanceOf(ClientException.class)
        .hasMessageContaining("500");
  }

  @Test
  void testClassifyWithConfig() {
    stubFor(
        post(urlPathEqualTo("/predict"))
            .willReturn(
                aResponse()
                    .withBodyFile("classifyResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var xTrain = List.of(List.of((Object) 1.0));
    final var yTrain = List.of((Object) 0);
    final var xTest = List.of(List.of((Object) 1.5));

    client
        .classifier()
        .nEstimators(32)
        .randomState(42)
        .balanceProbabilities(true)
        .fitMode(TabPfnFitMode.FIT_WITH_CACHE)
        .predict(xTrain, yTrain, xTest);

    verify(
        postRequestedFor(urlPathEqualTo("/predict"))
            .withRequestBody(
                equalToJson(
                    """
                    {
                      "task_config": {
                        "task": "classification",
                        "tabpfn_config": {
                          "n_estimators": 32,
                          "fit_mode": "fit_with_cache",
                          "balance_probabilities": true,
                          "random_state": 42
                        },
                        "predict_params": { "output_type": "preds" }
                      },
                      "X_train": [[1.0]],
                      "y_train": [0],
                      "X_test": [[1.5]]
                    }
                    """,
                    true,
                    true)));
  }

  @Test
  void testClassifyCachedModel() {
    stubFor(
        post(urlPathEqualTo("/predict"))
            .willReturn(
                aResponse()
                    .withBodyFile("classifyResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var xTest = List.of(List.of((Object) 1.5));

    client.classifier().predictWithCachedModel("clf-model-id", xTest);

    verify(
        postRequestedFor(urlPathEqualTo("/predict"))
            .withRequestBody(
                equalToJson(
                    """
                    {
                      "task_config": {
                        "task": "classification",
                        "tabpfn_config": {},
                        "predict_params": { "output_type": "preds" }
                      },
                      "context": { "model_id": "clf-model-id" },
                      "X_test": [[1.5]]
                    }
                    """,
                    true,
                    true)));
  }

  @Test
  void testRegressQuantiles() {
    stubFor(
        post(urlPathEqualTo("/predict"))
            .willReturn(
                aResponse()
                    .withBody("{\"prediction\": [[1.0, 2.5, 4.0], [1.5, 3.0, 5.5]]}")
                    .withHeader("Content-Type", "application/json")));

    final var xTrain = List.of(List.of((Object) 1.0), List.of((Object) 2.0));
    final var yTrain = List.of((Number) 1.5, 3.0);
    final var xTest = List.of(List.of((Object) 1.1), List.of((Object) 2.1));

    final var response =
        client.regressor().predictQuantiles(xTrain, yTrain, xTest, List.of(0.1, 0.5, 0.9));

    assertThat(predictionValues(response)).hasSize(2);

    verify(
        postRequestedFor(urlPathEqualTo("/predict"))
            .withRequestBody(
                equalToJson(
                    """
                    {
                      "task_config": {
                        "task": "regression",
                        "tabpfn_config": {},
                        "predict_params": { "output_type": "quantiles", "quantiles": [0.1, 0.5, 0.9] }
                      },
                      "X_train": [[1.0], [2.0]],
                      "y_train": [1.5, 3.0],
                      "X_test": [[1.1], [2.1]]
                    }
                    """,
                    true,
                    true)));
  }

  @Test
  void testRegressWithConfig() {
    stubFor(
        post(urlPathEqualTo("/predict"))
            .willReturn(
                aResponse()
                    .withBodyFile("regressResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var xTrain = List.of(List.of((Object) 1.0));
    final var yTrain = List.of((Number) 2.5);
    final var xTest = List.of(List.of((Object) 1.1));

    client
        .regressor()
        .nEstimators(16)
        .randomState(0)
        .fitMode(TabPfnFitMode.LOW_MEMORY)
        .predict(xTrain, yTrain, xTest);

    verify(
        postRequestedFor(urlPathEqualTo("/predict"))
            .withRequestBody(
                equalToJson(
                    """
                    {
                      "task_config": {
                        "task": "regression",
                        "tabpfn_config": {
                          "n_estimators": 16,
                          "fit_mode": "low_memory",
                          "random_state": 0
                        },
                        "predict_params": { "output_type": "mean" }
                      },
                      "X_train": [[1.0]],
                      "y_train": [2.5],
                      "X_test": [[1.1]]
                    }
                    """,
                    true,
                    true)));
  }

  @Test
  void testErrorWithNoBody() {
    stubFor(post(anyUrl()).willReturn(aResponse().withStatus(503)));

    final var xTrain = List.of(List.of((Object) 1.0));
    final var yTrain = List.of((Object) 0);
    final var xTest = List.of(List.of((Object) 1.5));

    assertThatThrownBy(() -> client.classifier().predict(xTrain, yTrain, xTest))
        .isInstanceOf(ClientException.class)
        .hasMessageContaining("503");
  }

  @Test
  void testSuccessWithNoBody() {
    stubFor(post(urlPathEqualTo("/predict")).willReturn(aResponse().withStatus(200)));

    final var xTrain = List.of(List.of((Object) 1.0));
    final var yTrain = List.of((Object) 0);
    final var xTest = List.of(List.of((Object) 1.5));

    assertThatThrownBy(() -> client.classifier().predict(xTrain, yTrain, xTest))
        .isInstanceOf(ClientException.class)
        .hasMessageContaining("TabPFN HTTP request failed");
  }

  @Test
  @SuppressWarnings("unchecked")
  void testErrorWithNullEntity() throws Exception {
    final var mockApache = mock(HttpClient.class);
    ApacheHttpClient5Accessor.setHttpClientFactory(dest -> mockApache);

    doAnswer(
            inv -> {
              final var handler = (HttpClientResponseHandler<Object>) inv.getArgument(1);
              final var response = new BasicClassicHttpResponse(500, "Internal Server Error");
              // entity is null — no body on the error response
              return handler.handleResponse(response);
            })
        .when(mockApache)
        .execute(any(), any(HttpClientResponseHandler.class));

    final var xTrain = List.of(List.of((Object) 1.0));
    final var yTrain = List.of((Object) 0);
    final var xTest = List.of(List.of((Object) 1.5));

    assertThatThrownBy(() -> client.classifier().predict(xTrain, yTrain, xTest))
        .isInstanceOf(ClientException.class)
        .hasMessageContaining("500");
  }

  @Test
  void testRequestConverterCellTypes() {
    stubFor(
        post(urlPathEqualTo("/predict"))
            .willReturn(
                aResponse()
                    .withBodyFile("classifyResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var xTrain =
        List.of(
            List.of(
                (Object) true,
                "cat",
                1,
                2.5,
                new Object() {
                  @Override
                  public String toString() {
                    return "custom";
                  }
                }));
    final var yTrain = List.of((Object) 0);
    final var xTest = List.of(List.of((Object) false));

    client.classifier().predict(xTrain, yTrain, xTest);

    verify(
        postRequestedFor(urlPathEqualTo("/predict"))
            .withRequestBody(
                equalToJson(
                    """
                    {
                      "task_config": {
                        "task": "classification",
                        "tabpfn_config": {},
                        "predict_params": { "output_type": "preds" }
                      },
                      "X_train": [[true, "cat", 1, 2.5, "custom"]],
                      "y_train": [0],
                      "X_test": [[false]]
                    }
                    """,
                    true,
                    true)));
  }
}
