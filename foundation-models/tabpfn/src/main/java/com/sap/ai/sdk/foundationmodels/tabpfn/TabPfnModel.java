package com.sap.ai.sdk.foundationmodels.tabpfn;

import com.sap.ai.sdk.core.AiModel;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * TabPFN models available via SAP AI Core.
 *
 * <p>Please note that the list of models provided here might be outdated. Refer to the SAP AI Core
 * documentation for the latest model availability.
 *
 * @param name the deployment model name as registered in SAP AI Core.
 * @param version the optional model version.
 */
public record TabPfnModel(@Nonnull String name, @Nullable String version) implements AiModel {

  /** TabPFN 3.5 plus. */
  public static final TabPfnModel TABPFN_35_PLUS = new TabPfnModel("tabpfn-3.5-plus", null);

  /**
   * Create a new instance with the provided version.
   *
   * @param version the version string.
   * @return a new {@code TabPfnModel} with the given version.
   */
  @Nonnull
  public TabPfnModel withVersion(@Nonnull final String version) {
    return new TabPfnModel(name, version);
  }
}
