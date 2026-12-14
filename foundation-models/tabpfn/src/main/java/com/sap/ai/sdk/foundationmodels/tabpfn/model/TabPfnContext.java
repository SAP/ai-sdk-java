package com.sap.ai.sdk.foundationmodels.tabpfn.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;
import javax.annotation.Nonnull;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** References a server-cached model by ID, used in place of sending training data again. */
@Value
@Builder
@Jacksonized
@JsonInclude(Include.NON_NULL)
public class TabPfnContext {

  @JsonProperty("model_id")
  @Nonnull
  String modelId;
}
