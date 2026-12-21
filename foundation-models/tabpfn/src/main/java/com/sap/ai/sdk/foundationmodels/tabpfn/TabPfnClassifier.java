package com.sap.ai.sdk.foundationmodels.tabpfn;

import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.ClassifierConfig;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.ClassifierOutputType;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.ClassifierPredictParams;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.ClassifierTabPFNConfig;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictRequest;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictResponse;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * Client for the TabPFN classification endpoint.
 *
 * <p>Obtain an instance via {@link TabPfnClient#classifier()}.
 *
 * <p>Example:
 *
 * <pre>{@code
 * var result = TabPfnClient.forModel(TabPfnModel.TABPFN_35_PLUS)
 *     .classifier()
 *     .predict(xTrain, yTrain, xTest);
 * }</pre>
 */
@Setter
@Accessors(fluent = true)
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public class TabPfnClassifier {

  private final TabPfnHttpClient httpClient;

  /** Number of estimators (ensemble size). */
  @Nullable private Integer nEstimators;

  /**
   * Fit mode: {@code "fit_preprocessors"}, {@code "low_memory"}, {@code "fit_with_cache"}, or
   * {@code "batched"}.
   */
  @Nullable private String fitMode;

  /** Whether to balance class probabilities. */
  @Nullable private Boolean balanceProbabilities;

  /** Random seed for reproducibility. */
  @Nullable private Integer randomState;

  /**
   * Predict class labels for each row in {@code xTest}.
   *
   * @param xTrain training features, shape {@code [n_samples][n_features]}.
   * @param yTrain training labels, one entry per row (numeric class index or string label).
   * @param xTest test features, shape {@code [n_samples][n_features]}.
   * @return predicted class labels, one per test row.
   */
  @Nonnull
  public PredictResponse predict(
      @Nonnull final List<List<Object>> xTrain,
      @Nonnull final List<Object> yTrain,
      @Nonnull final List<List<Object>> xTest) {
    return httpClient.predict(buildRequest(xTrain, yTrain, xTest, ClassifierOutputType.PREDS));
  }

  /**
   * Predict class probabilities for each row in {@code xTest}.
   *
   * @param xTrain training features, shape {@code [n_samples][n_features]}.
   * @param yTrain training labels, one entry per row.
   * @param xTest test features, shape {@code [n_samples][n_features]}.
   * @return predicted probability vectors, one list per test row.
   */
  @Nonnull
  public PredictResponse predictProba(
      @Nonnull final List<List<Object>> xTrain,
      @Nonnull final List<Object> yTrain,
      @Nonnull final List<List<Object>> xTest) {
    return httpClient.predict(buildRequest(xTrain, yTrain, xTest, ClassifierOutputType.PROBAS));
  }

  /**
   * Predict class labels using a previously cached server-side model.
   *
   * @param modelId the {@code model_id} returned by an earlier call with {@code
   *     fitMode("fit_with_cache")}.
   * @param xTest test features.
   * @return predicted class labels.
   */
  @Nonnull
  public PredictResponse predictWithCachedModel(
      @Nonnull final String modelId, @Nonnull final List<List<Object>> xTest) {
    return httpClient.predict(buildRequestWithContext(modelId, xTest, ClassifierOutputType.PREDS));
  }

  @Nonnull
  private PredictRequest buildRequest(
      @Nonnull final List<List<Object>> xTrain,
      @Nonnull final List<Object> yTrain,
      @Nonnull final List<List<Object>> xTest,
      @Nonnull final ClassifierOutputType outputType) {
    final var yTrain2d =
        yTrain.stream().map(v -> (List<Object>) List.of(v)).collect(Collectors.toList());
    final var request =
        new PredictRequest().taskConfig(buildTaskConfig(outputType)).tabpfnSystems(null);
    request.setCustomField("X_train", xTrain);
    request.setCustomField("y_train", yTrain2d);
    request.setCustomField("X_test", xTest);
    return request;
  }

  @Nonnull
  private PredictRequest buildRequestWithContext(
      @Nonnull final String modelId,
      @Nonnull final List<List<Object>> xTest,
      @Nonnull final ClassifierOutputType outputType) {
    final var request =
        new PredictRequest().taskConfig(buildTaskConfig(outputType)).tabpfnSystems(null);
    request.setCustomField("context", Map.of("model_id", modelId));
    request.setCustomField("X_test", xTest);
    return request;
  }

  @Nonnull
  private ClassifierConfig buildTaskConfig(@Nonnull final ClassifierOutputType outputType) {
    final var tabpfnConfig = new ClassifierTabPFNConfig();
    tabpfnConfig.setnPreprocessingJobs(null);
    if (nEstimators != null) {
      tabpfnConfig.setnEstimators(nEstimators);
    }
    if (fitMode != null) {
      tabpfnConfig.setCustomField("fit_mode", fitMode);
    }
    if (balanceProbabilities != null) {
      tabpfnConfig.setBalanceProbabilities(balanceProbabilities);
    }
    if (randomState != null) {
      tabpfnConfig.setRandomState(randomState);
    }
    return new ClassifierConfig()
        .tabpfnConfig(tabpfnConfig)
        .predictParams(new ClassifierPredictParams().outputType(outputType));
  }
}
