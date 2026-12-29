package com.sap.ai.sdk.foundationmodels.openai;

import static com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.openai.models.ReasoningEffort;
import com.openai.models.responses.Response;
import com.openai.models.responses.ResponseCancelParams;
import com.openai.models.responses.ResponseCreateParams;
import com.openai.models.responses.ResponseDeleteParams;
import com.openai.models.responses.ResponseOutputMessage;
import com.openai.models.responses.ResponseRetrieveParams;
import com.openai.models.responses.ResponseStatus;
import com.openai.models.responses.ResponseStreamEvent;
import com.sap.cloud.sdk.cloudplatform.connectivity.ApacheHttpClient5Accessor;
import com.sap.cloud.sdk.cloudplatform.connectivity.ApacheHttpClient5Cache;
import com.sap.cloud.sdk.cloudplatform.connectivity.DefaultHttpDestination;
import javax.annotation.Nonnull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@WireMockTest
class AiCoreOpenAiClientTest {
  private AiCoreOpenAiClient client;

  @BeforeEach
  void setup(@Nonnull final WireMockRuntimeInfo server) {
    final var destination = DefaultHttpDestination.builder(server.getHttpBaseUrl()).build();
    client = AiCoreOpenAiClient.forDestination(destination);
    ApacheHttpClient5Accessor.setHttpClientCache(ApacheHttpClient5Cache.DISABLED);
  }

  @AfterEach
  void reset() {
    ApacheHttpClient5Accessor.setHttpClientCache(null);
    ApacheHttpClient5Accessor.setHttpClientFactory(null);
  }

  @Test
  void testSimpleResponseServiceCall() {
    final var responseService = client.responses();
    final var params =
        ResponseCreateParams.builder().input("What is the capital of France?").build();

    final Response response = responseService.create(params);

    assertThat(response).isNotNull();
    assertCreateResponse(response);
  }

  @Test
  void testSimpleResponseServiceCallAsync() {
    final var responseClientAsync = client.async().responses();
    final var params =
        ResponseCreateParams.builder().input("What is the capital of France?").build();

    final var response = responseClientAsync.create(params).join();

    assertThat(response).isNotNull();
    assertCreateResponse(response);
  }

  @Test
  void testStreamingResponseServiceCall() {
    final var responseService = client.responses();
    final var params =
        ResponseCreateParams.builder()
            .input("Complete the sentence - When life gives you lemon, ")
            .build();

    try (var stream = responseService.createStreaming(params)) {
      stream.stream().forEach(AiCoreOpenAiClientTest::assertCreateResponseStreaming);
    }
  }

  @Test
  void testRetrieveResponseServiceCall() {
    final var responseService = client.responses();
    final var params =
        ResponseRetrieveParams.builder()
            .responseId("resp_07bcc4ce7d57e28d006a19115b9848819588503af93015f462")
            .build();

    final var response = responseService.retrieve(params);

    assertThat(response).isNotNull();
    assertRetrieveResponse(response);
  }

  @Test
  void testCancelResponseServiceCall() {
    final var responseService = client.responses();
    final var params =
        ResponseCancelParams.builder()
            .responseId("resp_0960af38c651a868006a1911b68a448194b0918d31bfa6f586")
            .build();

    final var response = responseService.cancel(params);

    assertThat(response).isNotNull();
    assertCancelResponse(response);
  }

  @Test
  void testDeleteResponseServiceCall() {
    final var responseService = client.responses();
    final var params =
        ResponseDeleteParams.builder()
            .responseId("resp_07bcc4ce7d57e28d006a19115b9848819588503af93015f462")
            .build();

    assertThatNoException().isThrownBy(() -> responseService.delete(params));
    verify(
        deleteRequestedFor(
            urlMatching("/responses/resp_07bcc4ce7d57e28d006a19115b9848819588503af93015f462")));
  }

  static void assertRetrieveResponse(@Nonnull final Response response) {
    assertThat(response.id()).isPresent();
    assertThat(response.id().orElseThrow())
        .isEqualTo("resp_07bcc4ce7d57e28d006a19115b9848819588503af93015f462");
    assertThat(response.model().orElseThrow().asString()).isEqualTo("gpt-5-2025-08-07-dz-std");
    assertThat(response.status()).contains(ResponseStatus.COMPLETED);
    assertThat(response.background()).contains(false);
    assertThat(response.reasoning())
        .hasValueSatisfying(r -> assertThat(r.effort()).contains(ReasoningEffort.MEDIUM));

    final var usage = response.usage().orElseThrow();
    assertThat(usage.inputTokens().orElse(0L)).isEqualTo(9L);
    assertThat(usage.outputTokens().orElse(0L)).isEqualTo(120L);
    assertThat(usage.totalTokens().orElse(0L)).isEqualTo(129L);

    assertThat(response.output()).isPresent();
    final var output = response.output().orElseThrow();
    assertThat(output).isNotNull();
    final var item1 = output.get(0);
    assertThat(item1.isReasoning()).isTrue();
    final var item2 = output.get(1);
    assertThat(item2.isMessage()).isTrue();
    assertThat(item2.asMessage().content()).isPresent();
    assertThat(item2.asMessage().content()).isNotEmpty();
    final ResponseOutputMessage.Content content = item2.asMessage().content().orElseThrow().get(0);
    assertThat(content.isOutputText()).isTrue();
    assertThat(content.asOutputText().text()).isPresent();
    assertThat(content.asOutputText().text().orElseThrow())
        .isEqualTo("Hi! How can I help you today?");
  }

  static void assertCancelResponse(@Nonnull final Response response) {
    assertThat(response.id()).isPresent();
    assertThat(response.id().orElseThrow())
        .isEqualTo("resp_0960af38c651a868006a1911b68a448194b0918d31bfa6f586");
    assertThat(response.model().toString()).contains("gpt-5");
    assertThat(response.status()).contains(ResponseStatus.CANCELLED);
    assertThat(response.background()).contains(true);
    assertThat(response.reasoning())
        .hasValueSatisfying(r -> assertThat(r.effort()).contains(ReasoningEffort.HIGH));

    assertThat(response.maxOutputTokens()).contains(8000L);
    assertThat(response.usage()).isEmpty();

    assertThat(response.output().orElseThrow()).isEmpty();
  }

  static void assertCreateResponse(@Nonnull final Response response) {
    assertThat(response.model()).isPresent();
    assertThat(response.model().orElseThrow().asString()).isEqualTo("gpt-5-2025-08-07-dz-std");
    assertThat(response.status()).contains(ResponseStatus.COMPLETED);
    assertThat(response.reasoning())
        .hasValueSatisfying(r -> assertThat(r.effort()).contains(ReasoningEffort.MEDIUM));

    final var usage = response.usage().orElseThrow();
    assertThat(usage.inputTokens().orElse(0L)).isEqualTo(13L);
    assertThat(usage.outputTokens().orElse(0L)).isEqualTo(59L);
    assertThat(usage.totalTokens().orElse(0L)).isEqualTo(72L);

    assertThat(response.output()).isPresent();
    final var output = response.output().orElseThrow();

    final var item1 = output.get(0);
    assertThat(item1.isReasoning()).isTrue();
    final var item2 = output.get(1);
    assertThat(item2.isMessage()).isTrue();
    assertThat(item2.asMessage().content()).isPresent();
    assertThat(item2.asMessage().content().orElseThrow()).isNotEmpty();

    final ResponseOutputMessage.Content content = item2.asMessage().content().orElseThrow().get(0);
    assertThat(content.isOutputText()).isTrue();
    assertThat(content.asOutputText().text().orElseThrow()).isEqualTo("Paris.");
  }

  static void assertCreateResponseStreaming(@Nonnull final ResponseStreamEvent event) {
    if (event.isCreated()) {
      assertThat(event.asCreated().response()).isPresent();
      assertThat(event.asCreated().response().orElseThrow().model().orElseThrow().asString())
          .isEqualTo("gpt-5-2025-08-07-dz-std");
      assertThat(event.asCreated().response().orElseThrow().status())
          .contains(ResponseStatus.IN_PROGRESS);
      assertThat(event.asCreated().response().orElseThrow().reasoning())
          .hasValueSatisfying(r -> assertThat(r.effort()).contains(ReasoningEffort.MEDIUM));
    }

    if (event.isOutputTextDelta()) {
      final var delta = event.asOutputTextDelta();
      assertThat(delta.delta()).isPresent();
      assertThat(delta.delta().orElseThrow()).isNotBlank();
    }

    if (event.isCompleted()) {
      assertThat(event.asCompleted().response()).isPresent();
      final var completed = event.asCompleted().response().orElseThrow();

      final var usage = completed.usage().orElseThrow();
      assertThat(usage.inputTokens().orElse(0L)).isEqualTo(17L);
      assertThat(usage.outputTokens().orElse(0L)).isEqualTo(195L);
      assertThat(usage.totalTokens().orElse(0L)).isEqualTo(212L);

      assertThat(completed.output()).isPresent();
      final var output = completed.output().orElseThrow();
      assertThat(output).isNotNull();
      final var item1 = output.get(0);
      assertThat(item1.isReasoning()).isTrue();
      final var item2 = output.get(1);
      assertThat(item2.isMessage()).isTrue();
      assertThat(item2.asMessage().content()).isPresent();
      assertThat(item2.asMessage().content().orElseThrow()).isNotEmpty();
      final ResponseOutputMessage.Content content =
          item2.asMessage().content().orElseThrow().get(0);
      assertThat(content.isOutputText()).isTrue();
      assertThat(content.asOutputText().text().orElseThrow()).contains("lemonade");
    }
  }
}
