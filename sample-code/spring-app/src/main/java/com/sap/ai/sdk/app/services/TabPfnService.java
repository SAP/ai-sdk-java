package com.sap.ai.sdk.app.services;

import static com.sap.ai.sdk.foundationmodels.tabpfn.TabPfnModel.TABPFN_35_PLUS;

import com.sap.ai.sdk.foundationmodels.tabpfn.TabPfnClient;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictResponse;
import java.util.List;
import javax.annotation.Nonnull;
import org.springframework.stereotype.Service;

/** Service to interact with the TabPFN model for tabular classification and regression. */
@Service
public class TabPfnService {

  // Minimal Iris-like dataset: 2 features (petal length, petal width), 3 classes
  private static final List<List<Object>> X_TRAIN =
      List.of(
          List.of(1.4, 0.2),
          List.of(1.3, 0.2),
          List.of(4.7, 1.4),
          List.of(4.5, 1.5),
          List.of(6.0, 2.5),
          List.of(5.9, 2.1));

  private static final List<Object> Y_TRAIN_CLASS = List.of(0, 0, 1, 1, 2, 2);

  private static final List<List<Object>> X_TEST =
      List.of(List.of(1.5, 0.3), List.of(4.6, 1.3), List.of(5.8, 2.2));

  // Regression training data: linear relationship
  private static final List<List<Object>> X_TRAIN_REG =
      List.of(
          List.of(1.0, 2.0),
          List.of(2.0, 3.0),
          List.of(3.0, 4.0),
          List.of(4.0, 5.0),
          List.of(5.0, 6.0));

  private static final List<Number> Y_TRAIN_REG = List.of(1.5, 2.5, 3.5, 4.5, 5.5);

  private static final List<List<Object>> X_TEST_REG =
      List.of(List.of(1.5, 2.5), List.of(3.5, 4.5));

  /**
   * Classify test samples using TabPFN, returning predicted class labels.
   *
   * @return the prediction response with class labels for each test sample.
   */
  @Nonnull
  public PredictResponse classify() {
    return TabPfnClient.forModel(TABPFN_35_PLUS)
        .classifier()
        .predict(X_TRAIN, Y_TRAIN_CLASS, X_TEST);
  }

  /**
   * Classify test samples using TabPFN, returning class probabilities.
   *
   * @return the prediction response with probability vectors for each test sample.
   */
  @Nonnull
  public PredictResponse classifyProba() {
    return TabPfnClient.forModel(TABPFN_35_PLUS)
        .classifier()
        .predictProbabilities(X_TRAIN, Y_TRAIN_CLASS, X_TEST);
  }

  /**
   * Regress test samples using TabPFN, returning predicted continuous values.
   *
   * @return the prediction response with numeric predictions for each test sample.
   */
  @Nonnull
  public PredictResponse regress() {
    return TabPfnClient.forModel(TABPFN_35_PLUS)
        .regressor()
        .predict(X_TRAIN_REG, Y_TRAIN_REG, X_TEST_REG);
  }
}
