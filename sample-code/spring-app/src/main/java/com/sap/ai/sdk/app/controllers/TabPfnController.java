package com.sap.ai.sdk.app.controllers;

import com.sap.ai.sdk.app.services.TabPfnService;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictResponse;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictResponsePrediction;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints for TabPFN tabular classification and regression operations. */
@RestController
@SuppressWarnings("unused")
public class TabPfnController {

  @Autowired private TabPfnService tabPfnService;

  /**
   * Classify test samples using TabPFN, returning predicted class labels.
   *
   * @param format optional query parameter; pass "json" to get a raw JSON response.
   * @return predicted class labels or the full JSON response.
   */
  @Nonnull
  @GetMapping("/tabpfn/classify")
  public Object classify(
      @Nullable @RequestParam(value = "format", required = false) final String format) {
    final var response = tabPfnService.classify();
    if ("json".equals(format)) {
      return response;
    }
    return formatResponse("Predicted classes", response);
  }

  /**
   * Classify test samples using TabPFN, returning class probabilities.
   *
   * @param format optional query parameter; pass "json" to get a raw JSON response.
   * @return probability vectors or the full JSON response.
   */
  @Nonnull
  @GetMapping("/tabpfn/classifyProba")
  public Object classifyProba(
      @Nullable @RequestParam(value = "format", required = false) final String format) {
    final var response = tabPfnService.classifyProba();
    if ("json".equals(format)) {
      return response;
    }
    return formatResponse("Class probabilities", response);
  }

  /**
   * Regress test samples using TabPFN, returning predicted continuous values.
   *
   * @param format optional query parameter; pass "json" to get a raw JSON response.
   * @return predicted values or the full JSON response.
   */
  @Nonnull
  @GetMapping("/tabpfn/regress")
  public Object regress(
      @Nullable @RequestParam(value = "format", required = false) final String format) {
    final var response = tabPfnService.regress();
    if ("json".equals(format)) {
      return response;
    }
    return formatResponse("Predicted values", response);
  }

  @Nonnull
  private static String formatResponse(
      @Nonnull final String label, @Nonnull final PredictResponse response) {
    final var prediction = response.getPrediction();
    final var values =
        prediction instanceof PredictResponsePrediction.ListOfObjects lof
            ? lof.values()
            : prediction;
    return label + ": " + values;
  }
}
