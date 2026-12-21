package com.sap.ai.sdk.foundationmodels.tabpfn;

import javax.annotation.Nonnull;

/** Fit mode for TabPFN. Controls how the model is fitted during inference. */
public enum TabPfnFitMode {
  /** Fit with minimal memory usage. */
  LOW_MEMORY("low_memory"),

  /** Fit only the preprocessing steps. */
  FIT_PREPROCESSORS("fit_preprocessors"),

  /** Fit in batches. */
  BATCHED("batched"),

  /** Fit and cache the model server-side for reuse in subsequent requests. */
  FIT_WITH_CACHE("fit_with_cache");

  private final String value;

  TabPfnFitMode(@Nonnull final String value) {
    this.value = value;
  }

  @Nonnull
  String getValue() {
    return value;
  }
}
