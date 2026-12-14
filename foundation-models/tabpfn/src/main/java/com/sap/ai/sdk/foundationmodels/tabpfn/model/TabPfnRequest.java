package com.sap.ai.sdk.foundationmodels.tabpfn.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/**
 * Request body for a TabPFN {@code POST /predict} call.
 *
 * <p>Either {@code xTrain} + {@code yTrain} (training data) or {@code context} (a cached {@code
 * model_id}) must be provided — not both.
 */
@Value
@Builder
@Jacksonized
@JsonInclude(Include.NON_NULL)
public class TabPfnRequest {

  @JsonProperty("task_config")
  @Nonnull
  TabPfnTaskConfig taskConfig;

  /** Training features. 2D list: {@code [n_samples][n_features]}. */
  @JsonProperty("X_train")
  @Nullable
  List<List<Object>> xTrain;

  /**
   * Training targets. 2D list: {@code [n_samples][1]}. Classification: label per row. Regression:
   * numeric value per row.
   */
  @JsonProperty("y_train")
  @Nullable
  List<List<Object>> yTrain;

  /** Test features to run inference on. 2D list: {@code [n_samples][n_features]}. */
  @JsonProperty("X_test")
  @Nonnull
  List<List<Object>> xTest;

  /** Reference to a server-cached model; replaces {@code xTrain}/{@code yTrain} when set. */
  @JsonProperty("context")
  @Nullable
  TabPfnContext context;

  /** Optional weights family, e.g. {@code "v3"} or {@code "v3.5"}. */
  @JsonProperty("model_version")
  @Nullable
  String modelVersion;
}
