package com.sap.ai.sdk.foundationmodels.tabpfn;

import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.FitMode;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictRequest;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictResponse;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.RegressorConfig;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.RegressorOutputType;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.RegressorPredictParams;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.RegressorTabPFNConfig;
import java.util.List;
import java.util.Map;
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
 * var result = TabPfnClient.forModel(TabPfnModel.TABPFN_35_PLUS)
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

  /** Fit mode controlling how the model is fitted during inference. */
  @Nullable private TabPfnFitMode fitMode;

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
  public PredictResponse predict(
      @Nonnull final List<List<Object>> xTrain,
      @Nonnull final List<Number> yTrain,
      @Nonnull final List<List<Object>> xTest) {
    return httpClient.predict(buildRequest(xTrain, yTrain, xTest, RegressorOutputType.MEAN, null));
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
  public PredictResponse predictQuantiles(
      @Nonnull final List<List<Object>> xTrain,
      @Nonnull final List<Number> yTrain,
      @Nonnull final List<List<Object>> xTest,
      @Nonnull final List<Double> quantiles) {
    return httpClient.predict(
        buildRequest(xTrain, yTrain, xTest, RegressorOutputType.QUANTILES, quantiles));
  }

  /**
   * Predict regression targets using a previously cached server-side model.
   *
   * @param modelId the {@code model_id} returned by an earlier call with {@link
   *     TabPfnFitMode#FIT_WITH_CACHE}.
   * @param xTest test features.
   * @return predicted mean values.
   */
  @Nonnull
  public PredictResponse predictWithCachedModel(
      @Nonnull final String modelId, @Nonnull final List<List<Object>> xTest) {
    return httpClient.predict(
        buildRequestWithContext(modelId, xTest, RegressorOutputType.MEAN, null));
  }

  @Nonnull
  private PredictRequest buildRequest(
      @Nonnull final List<List<Object>> xTrain,
      @Nonnull final List<Number> yTrain,
      @Nonnull final List<List<Object>> xTest,
      @Nonnull final RegressorOutputType outputType,
      @Nullable final List<Double> quantiles) {
    return PredictRequest.create()
        .taskConfig(buildTaskConfig(outputType, quantiles))
        .xTest(TabPfnRequestConverter.toXTest(xTest))
        .xTrain(TabPfnRequestConverter.toXTrain(xTrain))
        .yTrain(TabPfnRequestConverter.toYTrain(yTrain))
        .tabpfnSystems(null);
  }

  @Nonnull
  private PredictRequest buildRequestWithContext(
      @Nonnull final String modelId,
      @Nonnull final List<List<Object>> xTest,
      @Nonnull final RegressorOutputType outputType,
      @Nullable final List<Double> quantiles) {
    final var request =
        PredictRequest.create()
            .taskConfig(buildTaskConfig(outputType, quantiles))
            .xTest(TabPfnRequestConverter.toXTest(xTest))
            .tabpfnSystems(null);
    request.setCustomField("context", Map.of("model_id", modelId));
    return request;
  }

  @Nonnull
  private RegressorConfig buildTaskConfig(
      @Nonnull final RegressorOutputType outputType, @Nullable final List<Double> quantiles) {
    final var tabpfnConfig = RegressorTabPFNConfig.create().nPreprocessingJobs(null);
    if (nEstimators != null) {
      tabpfnConfig.nEstimators(nEstimators);
    }
    if (fitMode != null) {
      tabpfnConfig.fitMode(FitMode.fromValue(fitMode.getValue()));
    }
    if (randomState != null) {
      tabpfnConfig.randomState(randomState);
    }
    final var predictParams = RegressorPredictParams.create().outputType(outputType);
    if (quantiles != null) {
      final float[] quantilesArr = new float[quantiles.size()];
      for (int i = 0; i < quantiles.size(); i++) {
        quantilesArr[i] = quantiles.get(i).floatValue();
      }
      predictParams.quantiles(quantilesArr);
    }
    return RegressorConfig.create().tabpfnConfig(tabpfnConfig).predictParams(predictParams);
  }
}
