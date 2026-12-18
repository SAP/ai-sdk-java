package com.sap.ai.sdk.foundationmodels.tabpfn;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictResponsePrediction;
import java.io.IOException;
import java.util.List;
import javax.annotation.Nonnull;

/**
 * Custom Jackson deserializer for {@link PredictResponsePrediction}.
 *
 * <p>The generated interface declares multiple {@code @JsonCreator} delegates that conflict in
 * Jackson. This deserializer resolves the ambiguity: a flat JSON array becomes {@link
 * PredictResponsePrediction.ListOfObjects}, and a nested array becomes {@link
 * PredictResponsePrediction.ListOfListOfObjects}.
 */
class PredictResponsePredictionDeserializer extends StdDeserializer<PredictResponsePrediction> {

  @java.io.Serial private static final long serialVersionUID = 1L;

  PredictResponsePredictionDeserializer() {
    super(PredictResponsePrediction.class);
  }

  @Override
  @Nonnull
  public PredictResponsePrediction deserialize(
      @Nonnull final JsonParser p, @Nonnull final DeserializationContext ctxt) throws IOException {
    if (p.currentToken() != JsonToken.START_ARRAY) {
      throw ctxt.instantiationException(
          PredictResponsePrediction.class, "Expected JSON array for prediction");
    }
    final ObjectMapper mapper = (ObjectMapper) p.getCodec();
    final JsonNode node = mapper.readTree(p);
    if (node.isEmpty() || !node.get(0).isArray()) {
      final List<Object> flat = mapper.convertValue(node, new TypeReference<>() {});
      return new PredictResponsePrediction.ListOfObjects(flat);
    } else {
      final List<List<Object>> nested = mapper.convertValue(node, new TypeReference<>() {});
      return new PredictResponsePrediction.ListOfListOfObjects(nested);
    }
  }
}
