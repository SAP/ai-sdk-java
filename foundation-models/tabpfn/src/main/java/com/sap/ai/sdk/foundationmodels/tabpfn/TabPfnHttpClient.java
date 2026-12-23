package com.sap.ai.sdk.foundationmodels.tabpfn;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.sap.ai.sdk.core.JacksonConfiguration;
import com.sap.ai.sdk.core.common.ClientException;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictRequest;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictResponse;
import com.sap.ai.sdk.foundationmodels.tabpfn.generated.model.PredictResponsePrediction;
import com.sap.cloud.sdk.cloudplatform.connectivity.ApacheHttpClient5Accessor;
import com.sap.cloud.sdk.cloudplatform.connectivity.HttpDestination;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import javax.annotation.Nonnull;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.StringEntity;

/** Handles the HTTP transport for a single {@code POST /predict} call. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class TabPfnHttpClient {

  private static final String PREDICT_PATH = "predict";
  private static final ObjectMapper MAPPER;

  static {
    final var module = new SimpleModule();
    module.addDeserializer(
        PredictResponsePrediction.class, new PredictResponsePredictionDeserializer());
    MAPPER = JacksonConfiguration.getDefaultObjectMapper().copy().registerModule(module);
  }

  private final HttpDestination destination;

  @Nonnull
  PredictResponse predict(@Nonnull final PredictRequest request) {
    final var uri = destination.getUri().resolve(PREDICT_PATH);
    final var post = new HttpPost(uri);
    post.setHeader("Accept", "application/json");

    try {
      final var body = MAPPER.writeValueAsString(request);
      post.setEntity(new StringEntity(body, ContentType.APPLICATION_JSON));
    } catch (final JsonProcessingException e) {
      throw new ClientException("Failed to serialize TabPFN request", e);
    }

    final var apacheClient = ApacheHttpClient5Accessor.getHttpClient(destination);
    try {
      return apacheClient.execute(
          post,
          response -> {
            final int status = response.getCode();
            if (status >= 300) {
              final var entity = response.getEntity();
              final String body =
                  entity == null
                      ? ""
                      : new String(entity.getContent().readAllBytes(), StandardCharsets.UTF_8);
              throw new ClientException(
                  "TabPFN request failed with HTTP %d: %s".formatted(status, body));
            }
            final var entity = response.getEntity();
            if (entity == null || entity.getContent() == null) {
              throw new ClientException(
                  "TabPFN returned empty response with HTTP %d".formatted(status));
            }
            return MAPPER.readValue(response.getEntity().getContent(), PredictResponse.class);
          });
    } catch (final ClientException e) {
      throw e;
    } catch (final IOException e) {
      throw new ClientException("TabPFN HTTP request failed", e);
    }
  }
}
