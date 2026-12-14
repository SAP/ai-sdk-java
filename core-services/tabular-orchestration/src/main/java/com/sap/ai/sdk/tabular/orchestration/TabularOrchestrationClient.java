package com.sap.ai.sdk.tabular.orchestration;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.annotations.Beta;
import com.sap.ai.sdk.core.AiCoreService;
import com.sap.ai.sdk.core.JacksonConfiguration;
import com.sap.ai.sdk.tabular.orchestration.generated.model.PredictRequest;
import com.sap.ai.sdk.tabular.orchestration.generated.model.PredictionsInnerValueAnyOfInner;
import com.sap.ai.sdk.tabular.orchestration.generated.model.RPT1P6Response;
import com.sap.cloud.sdk.cloudplatform.connectivity.DefaultHttpDestination;
import com.sap.cloud.sdk.cloudplatform.connectivity.Header;
import com.sap.cloud.sdk.cloudplatform.connectivity.HttpDestination;
import com.sap.cloud.sdk.services.openapi.apache.apiclient.ApiClient;
import com.sap.cloud.sdk.services.openapi.apache.core.OpenApiRequestException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Supplier;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.val;

/**
 * Client for predictions using the Tabular AI Orchestration service.
 *
 * <p>For example, {@code new TabularOrchestrationClient().predictRpt16(request)} returns an RPT 1.6
 * response. Use {@link #prediction(String)} to select a custom resource group.
 *
 * @since 2.1.0
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
@Beta
public class TabularOrchestrationClient {
  @Nonnull private final AiCoreService service;
  @Nonnull private final Supplier<HttpDestination> destinationSupplier;
  @Nonnull private final List<Header> customHeaders;

  private static final String PREDICT_SCENARIO_ID = "tabular-orchestration";
  private static final ObjectMapper PREDICTION_MAPPER =
      JacksonConfiguration.getDefaultObjectMapper()
          .addMixIn(PredictionsInnerValueAnyOfInner.class, PredictionMixin.class);

  /** Default constructor. */
  public TabularOrchestrationClient() {
    this(new AiCoreService());
  }

  /**
   * Constructor with custom AI Core service instance.
   *
   * @param service The instance of AI Core service
   */
  public TabularOrchestrationClient(final @Nonnull AiCoreService service) {
    this(
        service,
        () -> service.getInferenceDestination().forScenario(PREDICT_SCENARIO_ID),
        List.of());
  }

  /**
   * Constructor with an inference destination pointing to a tabular deployment.
   *
   * <p>Use {@link #predictRpt16(PredictRequest)} directly to use this destination. Calling {@link
   * #prediction(String)} selects another deployment through the default AI Core service instead.
   *
   * @param destination the inference destination, including its resource group header.
   */
  public TabularOrchestrationClient(@Nonnull final HttpDestination destination) {
    this(new AiCoreService(), () -> destination, List.of());
  }

  /**
   * Get a prediction client using the resource group "default".
   *
   * @return The Predict Client.
   */
  @Nonnull
  public TabularOrchestrationClient prediction() {
    return prediction("default");
  }

  /**
   * Get a prediction client for the given resource group.
   *
   * @param resourceGroup The resource group to use for getting the tabular deployment and making
   *     the prediction request.
   * @return The Predict Client.
   */
  @Nonnull
  public TabularOrchestrationClient prediction(@Nonnull final String resourceGroup) {
    return new TabularOrchestrationClient(
        service,
        () -> service.getInferenceDestination(resourceGroup).forScenario(PREDICT_SCENARIO_ID),
        customHeaders);
  }

  /**
   * Make predictions using SAP RPT 1.6 through Tabular AI Orchestration.
   *
   * <p>The resource group header is supplied automatically by the inference destination. The
   * request must select an RPT model with a native RPT 1.6-compatible response format.
   *
   * @param predictRequest the prediction request.
   * @return the prediction response, including typed metadata and status.
   * @throws OpenApiRequestException if the request is missing or the API invocation fails.
   */
  @Nonnull
  @SuppressWarnings("PMD.PublicApiExposesModelType")
  public RPT1P6Response predictRpt16(@Nonnull final PredictRequest predictRequest)
      throws OpenApiRequestException {
    val destination =
        DefaultHttpDestination.fromDestination(destinationSupplier.get())
            .headers(customHeaders)
            .build();
    // Omit empty collections, which the predict endpoint rejects.
    val mapper =
        JacksonConfiguration.getDefaultObjectMapper()
            .setDefaultPropertyInclusion(JsonInclude.Include.NON_EMPTY);
    return ApiClient.create(destination)
        .withObjectMapper(mapper)
        .invokeAPI(
            "/predict",
            "POST",
            List.of(),
            List.of(),
            "",
            predictRequest,
            Map.of(),
            Map.of(),
            "application/json",
            "application/json",
            new TypeReference<>() {});
  }

  /**
   * Get the prediction candidates for a target column in one query row.
   *
   * <p>Classification returns its candidates in response order. A regression result is returned as
   * a single-element list. The original prediction data is not modified.
   *
   * @param response the prediction response.
   * @param rowIndex the zero-based query row index.
   * @param targetColumn the target column name.
   * @return the typed prediction candidates.
   * @throws IndexOutOfBoundsException if the row index is out of bounds.
   * @throws NoSuchElementException if the target column is absent.
   * @throws IllegalArgumentException if the prediction data cannot be converted.
   */
  @Nonnull
  @SuppressWarnings("PMD.PublicApiExposesModelType") // we consider model classes stable
  public static List<PredictionsInnerValueAnyOfInner> getPredictions(
      @Nonnull final RPT1P6Response response,
      final int rowIndex,
      @Nonnull final String targetColumn) {
    final var row = response.getPredictions().get(rowIndex);
    if (!row.containsKey(targetColumn)) {
      throw new NoSuchElementException(
          "No prediction for column '" + targetColumn + "' in row " + rowIndex + ".");
    }
    final var value = row.get(targetColumn);
    if (value == null) {
      throw new IllegalArgumentException(
          "Prediction for column '" + targetColumn + "' in row " + rowIndex + " is null.");
    }
    final var candidates = value instanceof List<?> ? value : List.of(value);
    return PREDICTION_MAPPER.convertValue(candidates, new TypeReference<>() {});
  }

  private interface PredictionMixin {
    @JsonProperty("confidenceInterval")
    @JsonAlias("confidence_interval")
    void setConfidenceInterval(@Nullable List<BigDecimal> confidenceInterval);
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
    val headers = new ArrayList<>(customHeaders);
    headers.add(new Header(key, value));
    return new TabularOrchestrationClient(service, destinationSupplier, headers);
  }
}
