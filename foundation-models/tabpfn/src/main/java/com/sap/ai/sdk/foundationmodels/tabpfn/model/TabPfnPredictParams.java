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

/** Prediction output options forwarded as {@code task_config.predict_params}. */
@Value
@Builder
@Jacksonized
@JsonInclude(Include.NON_NULL)
public class TabPfnPredictParams {

  /** The type of prediction output requested. */
  @JsonProperty("output_type")
  @Nonnull
  String outputType;

  /** Quantile levels, only used when {@code output_type} is {@code "quantiles"}. */
  @JsonProperty("quantiles")
  @Nullable
  List<Double> quantiles;
}
