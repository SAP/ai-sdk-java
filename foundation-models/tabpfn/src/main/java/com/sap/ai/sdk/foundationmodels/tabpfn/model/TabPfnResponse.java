package com.sap.ai.sdk.foundationmodels.tabpfn.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** Response from a TabPFN {@code POST /predict} call. */
@Value
@Jacksonized
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class TabPfnResponse {

  /**
   * The model's predictions.
   *
   * <ul>
   *   <li>Classification {@code output_type="preds"}: flat list of class labels.
   *   <li>Classification {@code output_type="probas"}: list of probability vectors.
   *   <li>Regression: flat list of numeric values.
   * </ul>
   */
  @JsonProperty("prediction")
  @Nonnull
  List<Object> prediction;

  /**
   * Present when {@code fit_mode="fit_with_cache"} was requested; identifies the server-side model
   * for subsequent calls that want to skip re-sending training data.
   */
  @JsonProperty("model_id")
  @Nullable
  String modelId;
}
