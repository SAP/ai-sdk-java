package com.sap.ai.sdk.foundationmodels.tabpfn.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;
import javax.annotation.Nonnull;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** Wraps task type, model configuration, and prediction parameters for a single predict request. */
@Value
@Builder
@Jacksonized
@JsonInclude(Include.NON_NULL)
public class TabPfnTaskConfig {

  /** Either {@code "classification"} or {@code "regression"}. */
  @JsonProperty("task")
  @Nonnull
  String task;

  @JsonProperty("tabpfn_config")
  @Nonnull
  TabPfnConfig tabpfnConfig;

  @JsonProperty("predict_params")
  @Nonnull
  TabPfnPredictParams predictParams;
}
