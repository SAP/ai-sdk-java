package com.sap.ai.sdk.foundationmodels.tabpfn;

import com.sap.ai.sdk.core.AiCoreService;
import com.sap.ai.sdk.core.DeploymentResolutionException;
import com.sap.cloud.sdk.cloudplatform.connectivity.HttpDestination;
import javax.annotation.Nonnull;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/**
 * Entry point for TabPFN inference via SAP AI Core.
 *
 * <p>Resolves a deployment for the given model, then provides {@link TabPfnClassifier} and {@link
 * TabPfnRegressor} instances that route their HTTP calls through SAP Cloud SDK's Apache HttpClient
 * for automatic OAuth token refresh and destination management.
 *
 * <p>Usage:
 *
 * <pre>{@code
 * var result = TabPfnClient.forModel(TabPfnModel.TABPFN_35_PLUS)
 *     .classifier()
 *     .predict(xTrain, yTrain, xTest);
 * }</pre>
 *
 * @since 1.27.0
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public class TabPfnClient {

  private static final String DEFAULT_RESOURCE_GROUP = "default";

  private final HttpDestination destination;

  /**
   * Create a client for a deployment serving the specified model in the default resource group.
   *
   * @param model the TabPFN model to target.
   * @return a configured client instance.
   * @throws DeploymentResolutionException if no running deployment is found for the model.
   */
  @Nonnull
  public static TabPfnClient forModel(@Nonnull final TabPfnModel model) {
    return forModel(model, DEFAULT_RESOURCE_GROUP);
  }

  /**
   * Create a client for a deployment serving the specified model in the given resource group.
   *
   * @param model the TabPFN model to target.
   * @param resourceGroup the resource group containing the deployment.
   * @return a configured client instance.
   * @throws DeploymentResolutionException if no running deployment is found for the model.
   */
  @Nonnull
  public static TabPfnClient forModel(
      @Nonnull final TabPfnModel model, @Nonnull final String resourceGroup) {
    final var destination =
        new AiCoreService().getInferenceDestination(resourceGroup).forModel(model);
    return forDestination(destination);
  }

  @Nonnull
  static TabPfnClient forDestination(@Nonnull final HttpDestination destination) {
    return new TabPfnClient(destination);
  }

  /**
   * Returns a classifier that sends requests to the deployment's {@code /predict} endpoint.
   *
   * @return a new {@link TabPfnClassifier} instance.
   */
  @Nonnull
  public TabPfnClassifier classifier() {
    return new TabPfnClassifier(new TabPfnHttpClient(destination));
  }

  /**
   * Returns a regressor that sends requests to the deployment's {@code /predict} endpoint.
   *
   * @return a new {@link TabPfnRegressor} instance.
   */
  @Nonnull
  public TabPfnRegressor regressor() {
    return new TabPfnRegressor(new TabPfnHttpClient(destination));
  }
}
