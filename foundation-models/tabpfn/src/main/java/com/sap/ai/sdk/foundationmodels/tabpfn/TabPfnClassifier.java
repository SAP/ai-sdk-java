package com.sap.ai.sdk.foundationmodels.tabpfn;

import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.ClassifierConfig;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.ClassifierOutputType;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.ClassifierPredictParams;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.ClassifierTabPFNConfig;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.FitMode;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictRequest;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictResponse;
import java.util.List;
import java.util.Map;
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

  /** Fit mode controlling how the model is fitted during inference. */
  @Nullable private TabPfnFitMode fitMode;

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
  public PredictResponse predictProbabilities(
      @Nonnull final List<List<Object>> xTrain,
      @Nonnull final List<Object> yTrain,
      @Nonnull final List<List<Object>> xTest) {
    return httpClient.predict(buildRequest(xTrain, yTrain, xTest, ClassifierOutputType.PROBAS));
  }

  /**
   * Predict class labels using a previously cached server-side model.
   *
   * @param modelId the {@code model_id} returned by an earlier call with {@link
   *     TabPfnFitMode#FIT_WITH_CACHE}.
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
    return PredictRequest.create()
        .taskConfig(buildTaskConfig(outputType))
        .xTest(TabPfnRequestConverter.toXTest(xTest))
        .xTrain(TabPfnRequestConverter.toXTrain(xTrain))
        .yTrain(TabPfnRequestConverter.toYTrain(yTrain))
        .tabpfnSystems(null);
  }

  @Nonnull
  private PredictRequest buildRequestWithContext(
      @Nonnull final String modelId,
      @Nonnull final List<List<Object>> xTest,
      @Nonnull final ClassifierOutputType outputType) {
    final var request =
        PredictRequest.create()
            .taskConfig(buildTaskConfig(outputType))
            .xTest(TabPfnRequestConverter.toXTest(xTest))
            .tabpfnSystems(null);
    request.setCustomField("context", Map.of("model_id", modelId));
    return request;
  }

  @Nonnull
  private ClassifierConfig buildTaskConfig(@Nonnull final ClassifierOutputType outputType) {
    final var tabpfnConfig = ClassifierTabPFNConfig.create().nPreprocessingJobs(null);
    if (nEstimators != null) {
      tabpfnConfig.nEstimators(nEstimators);
    }
    if (fitMode != null) {
      tabpfnConfig.fitMode(FitMode.fromValue(fitMode.getValue()));
    }
    if (balanceProbabilities != null) {
      tabpfnConfig.balanceProbabilities(balanceProbabilities);
    }
    if (randomState != null) {
      tabpfnConfig.randomState(randomState);
    }
    return ClassifierConfig.create()
        .tabpfnConfig(tabpfnConfig)
        .predictParams(ClassifierPredictParams.create().outputType(outputType));
  }
}
