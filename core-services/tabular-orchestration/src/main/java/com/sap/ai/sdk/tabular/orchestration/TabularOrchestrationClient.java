package com.sap.ai.sdk.tabular.orchestration;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.type.TypeReference;
import com.google.common.annotations.Beta;
import com.sap.ai.sdk.core.AiCoreService;
import com.sap.ai.sdk.core.JacksonConfiguration;
import com.sap.ai.sdk.tabular.orchestration.generated.model.PredictRequest;
import com.sap.ai.sdk.tabular.orchestration.generated.model.RPT1P6Response;
import com.sap.cloud.sdk.cloudplatform.connectivity.DefaultHttpDestination;
import com.sap.cloud.sdk.cloudplatform.connectivity.Header;
import com.sap.cloud.sdk.cloudplatform.connectivity.HttpDestination;
import com.sap.cloud.sdk.services.openapi.apache.apiclient.ApiClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Tolerate;
import lombok.val;

/**
 * Client for the Tabular AI Orchestration predict API.
 *
 * @since 2.1.0
 */
@RequiredArgsConstructor(access = AccessLevel.PUBLIC)
@Beta
public class TabularOrchestrationClient {
  @Nonnull private final AiCoreService service;
  // TODO check if this is still needed
  @Nonnull private final String basePath;
  @Nonnull private final List<Header> customHeaders = new ArrayList<>();

  // Only set in tests, to bypass real deployment resolution for the Predict API.
  @Nullable private HttpDestination predictDestinationOverride;

  static final String DEFAULT_BASE_PATH = "/v2/tcr/";
  private static final String PREDICT_SCENARIO_ID = "tabular-orchestration";

  /** Default constructor. */
  @Tolerate
  public TabularOrchestrationClient() {
    this(new AiCoreService());
  }

  /**
   * Constructor with custom AI Core service instance.
   *
   * @param service The instance of AI Core service
   */
  public TabularOrchestrationClient(final @Nonnull AiCoreService service) {
    this(service, DEFAULT_BASE_PATH);
  }

  /**
   * Build an {@link ApiClient} for the predict endpoint in the given resource group. Serialises
   * empty collections (columns/contextColumns/contextRows) as absent rather than as empty {@code
   * {}}/{@code []}, which the predict endpoint rejects.
   */
  @Nonnull
  private ApiClient apiClient(@Nonnull final String resourceGroup) {
    final HttpDestination inferenceDestination =
        predictDestinationOverride != null
            ? predictDestinationOverride
            : service.getInferenceDestination(resourceGroup).forScenario(PREDICT_SCENARIO_ID);
    val destination =
        DefaultHttpDestination.fromDestination(inferenceDestination).headers(customHeaders).build();
    val mapper =
        JacksonConfiguration.getDefaultObjectMapper()
            .setDefaultPropertyInclusion(JsonInclude.Include.NON_EMPTY);
    return ApiClient.create(destination).withObjectMapper(mapper);
  }

  /**
   * Run a prediction using the resource group "default".
   *
   * @param request the prediction request.
   * @return the prediction response.
   */
  @Nonnull
  public RPT1P6Response predict(@Nonnull final PredictRequest request) {
    return predict(request, "default");
  }

  /**
   * Run a prediction.
   *
   * <p>Posts the request to the predict endpoint and deserialises the response into {@link
   * RPT1P6Response}. Unlike the generated predict client (whose return type follows the response
   * {@code anyOf}), this fixes the response to the RPT schema so the metadata is directly readable.
   *
   * @param request The prediction request.
   * @param resourceGroup The resource group to use for getting the tabular deployment and making
   *     the prediction request.
   * @return The prediction response.
   */
  @Nonnull
  public RPT1P6Response predict(
      @Nonnull final PredictRequest request, @Nonnull final String resourceGroup) {
    final Map<String, String> headerParams = new HashMap<>();
    return Objects.requireNonNull(
        apiClient(resourceGroup)
            .invokeAPI(
                "/predict",
                "POST",
                new ArrayList<>(),
                new ArrayList<>(),
                "",
                request,
                headerParams,
                new HashMap<>(),
                "application/json",
                "application/json",
                new TypeReference<RPT1P6Response>() {}),
        "Predict response was null");
  }

  /**
   * Create a new Tabular client with a custom header added to every call made with this client.
   *
   * @param key the key of the custom header to add
   * @param value the value of the custom header to add
   * @return a new client.
   */
  @Nonnull
  public TabularOrchestrationClient withHeader(
      @Nonnull final String key, @Nonnull final String value) {
    final var newClient = new TabularOrchestrationClient(this.service, this.basePath);
    newClient.customHeaders.addAll(this.customHeaders);
    newClient.customHeaders.add(new Header(key, value));
    return newClient;
  }

  /**
   * Override the destination used for {@link #predict(PredictRequest)}, bypassing deployment
   * resolution.
   *
   * <p>This is intended for testing purposes only.
   *
   * @param destination The destination to use for Predict API calls.
   * @return this client, for chaining.
   */
  @Nonnull
  TabularOrchestrationClient withPredictDestination(@Nonnull final HttpDestination destination) {
    this.predictDestinationOverride = destination;
    return this;
  }
}
