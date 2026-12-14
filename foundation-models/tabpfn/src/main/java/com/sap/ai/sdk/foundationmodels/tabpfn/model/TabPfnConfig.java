package com.sap.ai.sdk.foundationmodels.tabpfn.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;
import javax.annotation.Nullable;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** TabPFN model configuration, forwarded as {@code task_config.tabpfn_config}. */
@Value
@Builder
@Jacksonized
@JsonInclude(Include.NON_NULL)
public class TabPfnConfig {

  @JsonProperty("n_estimators")
  @Nullable
  Integer nEstimators;

  @JsonProperty("fit_mode")
  @Nullable
  String fitMode;

  /** Only meaningful for classification tasks. */
  @JsonProperty("balance_probabilities")
  @Nullable
  Boolean balanceProbabilities;

  @JsonProperty("random_state")
  @Nullable
  Integer randomState;

  @JsonProperty("n_preprocessing_jobs")
  @Nullable
  Integer nPreprocessingJobs;

  @JsonProperty("memory_saving_mode")
  @Nullable
  Object memorySavingMode;
}
