package com.sap.ai.sdk.app.controllers;

import static com.sap.ai.sdk.foundationmodels.tabpfn.TabPfnModel.TABPFN_35_PLUS;
import static org.assertj.core.api.Assertions.assertThat;

import com.sap.ai.sdk.foundationmodels.tabpfn.TabPfnClient;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictResponsePrediction;
import java.util.List;
import org.junit.jupiter.api.Test;

class TabPfnTest {

  // Minimal toy dataset: 2 features (petal length, petal width), 3 classes (0, 1, 2)
  private static final List<List<Object>> X_TRAIN =
      List.of(
          List.of(1.4, 0.2),
          List.of(1.3, 0.2),
          List.of(4.7, 1.4),
          List.of(4.5, 1.5),
          List.of(6.0, 2.5),
          List.of(5.9, 2.1));

  private static final List<Object> Y_TRAIN = List.of(0, 0, 1, 1, 2, 2);

  private static final List<List<Object>> X_TEST =
      List.of(List.of(1.5, 0.3), List.of(4.6, 1.3), List.of(5.8, 2.2));

  @Test
  void classify() {
    final var response =
        TabPfnClient.forModel(TABPFN_35_PLUS).classifier().predict(X_TRAIN, Y_TRAIN, X_TEST);

    final var prediction = (PredictResponsePrediction.ListOfObjects) response.getPrediction();
    assertThat(prediction.values()).hasSize(3);
    // Each prediction is a class label (0, 1, or 2)
    assertThat(prediction.values())
        .allSatisfy(p -> assertThat((int) ((Number) p).doubleValue()).isBetween(0, 2));
  }

  @Test
  void classifyProba() {
    final var response =
        TabPfnClient.forModel(TABPFN_35_PLUS)
            .classifier()
            .predictProbabilities(X_TRAIN, Y_TRAIN, X_TEST);

    final var prediction = (PredictResponsePrediction.ListOfListOfObjects) response.getPrediction();
    assertThat(prediction.values()).hasSize(3);
    // Each entry is a probability vector over 3 classes
    for (final var entry : prediction.values()) {
      @SuppressWarnings("unchecked")
      final var probs = (List<Number>) (List<?>) entry;
      assertThat(probs).hasSize(3);
      final double sum = probs.stream().mapToDouble(Number::doubleValue).sum();
      assertThat(sum).isBetween(0.99, 1.01);
    }
  }

  @Test
  void regress() {
    // Regression dataset: predict a continuous target from two features
    final List<List<Object>> xTrain =
        List.of(
            List.of(1.0, 2.0),
            List.of(2.0, 3.0),
            List.of(3.0, 4.0),
            List.of(4.0, 5.0),
            List.of(5.0, 6.0));
    final List<Number> yTrain = List.of(1.5, 2.5, 3.5, 4.5, 5.5);
    final List<List<Object>> xTest = List.of(List.of(1.5, 2.5), List.of(3.5, 4.5));

    final var response =
        TabPfnClient.forModel(TABPFN_35_PLUS).regressor().predict(xTrain, yTrain, xTest);

    final var prediction = (PredictResponsePrediction.ListOfObjects) response.getPrediction();
    assertThat(prediction.values()).hasSize(2);
    assertThat(prediction.values())
        .allSatisfy(p -> assertThat(((Number) p).doubleValue()).isFinite());
  }
}
