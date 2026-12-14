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
 * Client for the TabPFN classification endpoint.
 *
 * <p>Obtain an instance via {@link TabPfnClient#classifier()}.
 *
 * <p>Example:
 *
 * <pre>{@code
 * var result = TabPfnClient.forModel(TabPfnModel.TABPFN_V2)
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
  public TabPfnResponse predict(
      @Nonnull final List<List<Object>> xTrain,
      @Nonnull final List<Object> yTrain,
      @Nonnull final List<List<Object>> xTest) {
    return httpClient.predict(buildRequest(xTrain, yTrain, xTest, "preds"));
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
  public TabPfnResponse predictProba(
      @Nonnull final List<List<Object>> xTrain,
      @Nonnull final List<Object> yTrain,
      @Nonnull final List<List<Object>> xTest) {
    return httpClient.predict(buildRequest(xTrain, yTrain, xTest, "probas"));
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
  public TabPfnResponse predictWithCachedModel(
      @Nonnull final String modelId, @Nonnull final List<List<Object>> xTest) {
    return httpClient.predict(buildRequestWithContext(modelId, xTest, "preds"));
  }

  @Nonnull
  private TabPfnRequest buildRequest(
      @Nonnull final List<List<Object>> xTrain,
      @Nonnull final List<Object> yTrain,
      @Nonnull final List<List<Object>> xTest,
      @Nonnull final String outputType) {
    // y_train is sent as 2D [[v], [v], ...] per the API contract.
    final var yTrain2d =
        yTrain.stream().map(v -> (List<Object>) List.of(v)).collect(Collectors.toList());
    return TabPfnRequest.builder()
        .taskConfig(buildTaskConfig(outputType))
        .xTrain(xTrain)
        .yTrain(yTrain2d)
        .xTest(xTest)
        .build();
  }

  @Nonnull
  private TabPfnRequest buildRequestWithContext(
      @Nonnull final String modelId,
      @Nonnull final List<List<Object>> xTest,
      @Nonnull final String outputType) {
    return TabPfnRequest.builder()
        .taskConfig(buildTaskConfig(outputType))
        .context(TabPfnContext.builder().modelId(modelId).build())
        .xTest(xTest)
        .build();
  }

  @Nonnull
  private TabPfnTaskConfig buildTaskConfig(@Nonnull final String outputType) {
    return TabPfnTaskConfig.builder()
        .task("classification")
        .tabpfnConfig(
            TabPfnConfig.builder()
                .nEstimators(nEstimators)
                .fitMode(fitMode)
                .balanceProbabilities(balanceProbabilities)
                .randomState(randomState)
                .build())
        .predictParams(TabPfnPredictParams.builder().outputType(outputType).build())
        .build();
  }
}
