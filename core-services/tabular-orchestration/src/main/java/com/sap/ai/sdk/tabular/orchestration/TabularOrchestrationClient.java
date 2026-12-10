package com.sap.ai.sdk.tabular.orchestration;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.google.common.annotations.Beta;
import com.sap.ai.sdk.core.AiCoreService;
import com.sap.ai.sdk.core.JacksonConfiguration;
import com.sap.ai.sdk.tabular.orchestration.generated.client.PredictApi;
import com.sap.cloud.sdk.cloudplatform.connectivity.DefaultHttpDestination;
import com.sap.cloud.sdk.cloudplatform.connectivity.Header;
import com.sap.cloud.sdk.cloudplatform.connectivity.HttpDestination;
import com.sap.cloud.sdk.services.openapi.apache.apiclient.ApiClient;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Tolerate;
import lombok.val;

/**
 * Service class for the Context Registry APIs.
 *
 * @since 2.1.0
 */
@RequiredArgsConstructor(access = AccessLevel.PUBLIC)
@Beta
public class TabularOrchestrationClient {
  @Nonnull private final AiCoreService service;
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
   * Get the Predict Client. This uses the resource group "default".
   *
   * @return The Predict Client.
   */
  @Nonnull
  public PredictApi prediction() {
    return prediction("default");
  }

  /**
   * Get the Predict Client.
   *
   * @param resourceGroup The resource group to use for getting the tabular deployment and making
   *     the prediction request.
   * @return The Predict Client.
   */
  @Nonnull
  public PredictApi prediction(@Nonnull final String resourceGroup) {
    final HttpDestination inferenceDestination =
        predictDestinationOverride != null
            ? predictDestinationOverride
            : service.getInferenceDestination(resourceGroup).forScenario(PREDICT_SCENARIO_ID);
    val destination =
        DefaultHttpDestination.fromDestination(inferenceDestination).headers(customHeaders).build();
    // Serialise empty collections (columns/contextColumns/contextRows) as absent rather than as
    // empty {}/[], which the predict endpoint rejects.
    val mapper =
        JacksonConfiguration.getDefaultObjectMapper()
            .setDefaultPropertyInclusion(JsonInclude.Include.NON_EMPTY);
    return new PredictApi(ApiClient.create(destination).withObjectMapper(mapper));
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
   * Override the destination used for {@link #prediction()}, bypassing deployment resolution.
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
