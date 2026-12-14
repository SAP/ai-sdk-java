package com.sap.ai.sdk.foundationmodels.tabpfn;

import com.sap.ai.sdk.foundationmodels.tabpfn.model.TabPfnConfig;
import com.sap.ai.sdk.foundationmodels.tabpfn.model.TabPfnContext;
import com.sap.ai.sdk.foundationmodels.tabpfn.model.TabPfnPredictParams;
import com.sap.ai.sdk.foundationmodels.tabpfn.model.TabPfnRequest;
import com.sap.ai.sdk.foundationmodels.tabpfn.model.TabPfnResponse;
import com.sap.ai.sdk.foundationmodels.tabpfn.model.TabPfnTaskConfig;
import java.util.List;
import java.util.stream.Collectors;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * Client for the TabPFN regression endpoint.
 *
 * <p>Obtain an instance via {@link TabPfnClient#regressor()}.
 *
 * <p>Example:
 *
 * <pre>{@code
 * var result = TabPfnClient.forModel(TabPfnModel.TABPFN_V2)
 *     .regressor()
 *     .predict(xTrain, yTrain, xTest);
 * }</pre>
 */
@Setter
@Accessors(fluent = true)
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public class TabPfnRegressor {

  private final TabPfnHttpClient httpClient;

  /** Number of estimators (ensemble size). */
  @Nullable private Integer nEstimators;

  /**
   * Fit mode: {@code "fit_preprocessors"}, {@code "low_memory"}, {@code "fit_with_cache"}, or
   * {@code "batched"}.
   */
  @Nullable private String fitMode;

  /** Random seed for reproducibility. */
  @Nullable private Integer randomState;

  /**
   * Predict regression targets (mean) for each row in {@code xTest}.
   *
   * @param xTrain training features, shape {@code [n_samples][n_features]}.
   * @param yTrain training targets, one numeric value per row.
   * @param xTest test features, shape {@code [n_samples][n_features]}.
   * @return predicted mean values, one per test row.
   */
  @Nonnull
  public TabPfnResponse predict(
      @Nonnull final List<List<Object>> xTrain,
      @Nonnull final List<Number> yTrain,
      @Nonnull final List<List<Object>> xTest) {
    return httpClient.predict(buildRequest(xTrain, yTrain, xTest, "mean", null));
  }

  /**
   * Predict regression quantiles for each row in {@code xTest}.
   *
   * @param xTrain training features.
   * @param yTrain training targets.
   * @param xTest test features.
   * @param quantiles quantile levels, e.g. {@code List.of(0.1, 0.5, 0.9)}.
   * @return predicted quantile vectors, one list per test row.
   */
  @Nonnull
  public TabPfnResponse predictQuantiles(
      @Nonnull final List<List<Object>> xTrain,
      @Nonnull final List<Number> yTrain,
      @Nonnull final List<List<Object>> xTest,
      @Nonnull final List<Double> quantiles) {
    return httpClient.predict(buildRequest(xTrain, yTrain, xTest, "quantiles", quantiles));
  }

  /**
   * Predict regression targets using a previously cached server-side model.
   *
   * @param modelId the {@code model_id} returned by an earlier call with {@code
   *     fitMode("fit_with_cache")}.
   * @param xTest test features.
   * @return predicted mean values.
   */
  @Nonnull
  public TabPfnResponse predictWithCachedModel(
      @Nonnull final String modelId, @Nonnull final List<List<Object>> xTest) {
    return httpClient.predict(buildRequestWithContext(modelId, xTest, "mean", null));
  }

  @Nonnull
  private TabPfnRequest buildRequest(
      @Nonnull final List<List<Object>> xTrain,
      @Nonnull final List<Number> yTrain,
      @Nonnull final List<List<Object>> xTest,
      @Nonnull final String outputType,
      @Nullable final List<Double> quantiles) {
    final List<List<Object>> yTrain2d =
        yTrain.stream().map(v -> List.<Object>of(v)).collect(Collectors.toList());
    return TabPfnRequest.builder()
        .taskConfig(buildTaskConfig(outputType, quantiles))
        .xTrain(xTrain)
        .yTrain(yTrain2d)
        .xTest(xTest)
        .build();
  }

  @Nonnull
  private TabPfnRequest buildRequestWithContext(
      @Nonnull final String modelId,
      @Nonnull final List<List<Object>> xTest,
      @Nonnull final String outputType,
      @Nullable final List<Double> quantiles) {
    return TabPfnRequest.builder()
        .taskConfig(buildTaskConfig(outputType, quantiles))
        .context(TabPfnContext.builder().modelId(modelId).build())
        .xTest(xTest)
        .build();
  }

  @Nonnull
  private TabPfnTaskConfig buildTaskConfig(
      @Nonnull final String outputType, @Nullable final List<Double> quantiles) {
    return TabPfnTaskConfig.builder()
        .task("regression")
        .tabpfnConfig(
            TabPfnConfig.builder()
                .nEstimators(nEstimators)
                .fitMode(fitMode)
                .randomState(randomState)
                .build())
        .predictParams(
            TabPfnPredictParams.builder().outputType(outputType).quantiles(quantiles).build())
        .build();
  }
}
