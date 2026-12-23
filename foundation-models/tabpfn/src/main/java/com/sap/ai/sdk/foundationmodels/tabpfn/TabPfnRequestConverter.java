package com.sap.ai.sdk.foundationmodels.tabpfn;

import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictRequestXTest;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictRequestXTrain;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictRequestXTrainOneOfInnerInner;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictRequestYTrain;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;
import javax.annotation.Nonnull;

/** Converts plain Java collections to the typed request wrappers expected by the TabPFN API. */
class TabPfnRequestConverter {

  private TabPfnRequestConverter() {}

  @Nonnull
  static PredictRequestXTrain toXTrain(@Nonnull final List<List<Object>> rows) {
    return PredictRequestXTrain.createListOfListOfPredictRequestXTrainOneOfInnerInners(
        rows.stream()
            .map(row ->
                row.stream().map(TabPfnRequestConverter::toCell).collect(Collectors.toList()))
            .collect(Collectors.toList()));
  }

  @Nonnull
  static PredictRequestXTest toXTest(@Nonnull final List<List<Object>> rows) {
    return PredictRequestXTest.createListOfListOfPredictRequestXTrainOneOfInnerInners(
        rows.stream()
            .map(row ->
                row.stream().map(TabPfnRequestConverter::toCell).collect(Collectors.toList()))
            .collect(Collectors.toList()));
  }

  @Nonnull
  static PredictRequestYTrain toYTrain(@Nonnull final List<?> values) {
    return PredictRequestYTrain.createListOfPredictRequestXTrainOneOfInnerInners(
        values.stream().map(TabPfnRequestConverter::toCell).collect(Collectors.toList()));
  }

  @Nonnull
  static PredictRequestXTrainOneOfInnerInner toCell(@Nonnull final Object value) {
    if (value instanceof Integer i) {
      return PredictRequestXTrainOneOfInnerInner.create(i);
    } else if (value instanceof Boolean b) {
      return PredictRequestXTrainOneOfInnerInner.create(b);
    } else if (value instanceof String s) {
      return PredictRequestXTrainOneOfInnerInner.create(s);
    } else if (value instanceof Number n) {
      return PredictRequestXTrainOneOfInnerInner.create(BigDecimal.valueOf(n.doubleValue()));
    }
    return PredictRequestXTrainOneOfInnerInner.create(value.toString());
  }
}
