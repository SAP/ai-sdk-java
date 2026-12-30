package com.sap.ai.sdk.foundationmodels.openai;

import static com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.openai.models.ChatModel;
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

    final var result = responseService.delete(params);
    assertThat(result.idOrThrow())
        .isEqualTo("resp_07bcc4ce7d57e28d006a19115b9848819588503af93015f462");
    assertThat(result.deletedOrThrow()).isTrue();
    verify(
        deleteRequestedFor(
            urlMatching("/responses/resp_07bcc4ce7d57e28d006a19115b9848819588503af93015f462")));
  }

  @Test
  void testDeleteResponseServiceCallAsync() {
    final var params =
        ResponseDeleteParams.builder()
            .responseId("resp_07bcc4ce7d57e28d006a19115b9848819588503af93015f462")
            .build();

    final var result = client.async().responses().delete(params).join();
    assertThat(result.idOrThrow())
        .isEqualTo("resp_07bcc4ce7d57e28d006a19115b9848819588503af93015f462");
    assertThat(result.deletedOrThrow()).isTrue();
    verify(
        deleteRequestedFor(
            urlMatching("/responses/resp_07bcc4ce7d57e28d006a19115b9848819588503af93015f462")));
  }

  static void assertRetrieveResponse(@Nonnull final Response response) {
    assertThat(response.idOrThrow())
        .isEqualTo("resp_07bcc4ce7d57e28d006a19115b9848819588503af93015f462");
    assertThat(response.modelOrThrow().asString()).isEqualTo("gpt-5-2025-08-07-dz-std");
    assertThat(response.status()).contains(ResponseStatus.COMPLETED);
    assertThat(response.background()).contains(false);
    assertThat(response.reasoning())
        .hasValueSatisfying(r -> assertThat(r.effort()).contains(ReasoningEffort.MEDIUM));

    final var usage = response.usage().orElseThrow();
    assertThat(usage.inputTokensOrThrow()).isEqualTo(9L);
    assertThat(usage.outputTokensOrThrow()).isEqualTo(120L);
    assertThat(usage.totalTokensOrThrow()).isEqualTo(129L);

    final var output = response.outputOrThrow();
    assertThat(output).isNotNull();
    final var item1 = output.get(0);
    assertThat(item1.isReasoning()).isTrue();
    final var item2 = output.get(1);
    assertThat(item2.isMessage()).isTrue();
    assertThat(item2.asMessage().contentOrThrow()).isNotEmpty();
    final ResponseOutputMessage.Content content = item2.asMessage().contentOrThrow().get(0);
    assertThat(content.isOutputText()).isTrue();
    assertThat(content.asOutputText().textOrThrow()).isEqualTo("Hi! How can I help you today?");
  }

  static void assertCancelResponse(@Nonnull final Response response) {
    assertThat(response.idOrThrow())
        .isEqualTo("resp_0960af38c651a868006a1911b68a448194b0918d31bfa6f586");
    assertThat(response.modelOrThrow().asChat()).isEqualTo(ChatModel.GPT_6_LUNA);
    assertThat(response.status()).contains(ResponseStatus.CANCELLED);
    assertThat(response.background()).contains(true);
    assertThat(response.reasoning())
        .hasValueSatisfying(r -> assertThat(r.effort()).contains(ReasoningEffort.HIGH));

    assertThat(response.maxOutputTokens()).contains(8000L);
    assertThat(response.usage()).isEmpty();

    assertThat(response.outputOrThrow()).isEmpty();
  }

  static void assertCreateResponse(@Nonnull final Response response) {
    assertThat(response.modelOrThrow().asString()).isEqualTo("gpt-5-2025-08-07-dz-std");
    assertThat(response.status()).contains(ResponseStatus.COMPLETED);
    assertThat(response.reasoning())
        .hasValueSatisfying(r -> assertThat(r.effort()).contains(ReasoningEffort.MEDIUM));

    final var usage = response.usage().orElseThrow();
    assertThat(usage.inputTokensOrThrow()).isEqualTo(13L);
    assertThat(usage.outputTokensOrThrow()).isEqualTo(59L);
    assertThat(usage.totalTokensOrThrow()).isEqualTo(72L);

    final var output = response.outputOrThrow();
    assertThat(output).isNotNull();
    final var item1 = output.get(0);
    assertThat(item1.isReasoning()).isTrue();
    final var item2 = output.get(1);
    assertThat(item2.isMessage()).isTrue();
    assertThat(item2.asMessage().contentOrThrow()).isNotEmpty();
    final ResponseOutputMessage.Content content = item2.asMessage().contentOrThrow().get(0);
    assertThat(content.isOutputText()).isTrue();
    assertThat(content.asOutputText().textOrThrow()).isEqualTo("Paris.");
  }

  static void assertCreateResponseStreaming(@Nonnull final ResponseStreamEvent event) {
    if (event.isCreated()) {
      final var created = event.asCreated().responseOrThrow();
      assertThat(created).isNotNull();
      assertThat(created.modelOrThrow().asString()).isEqualTo("gpt-5-2025-08-07-dz-std");
      assertThat(created.status()).contains(ResponseStatus.IN_PROGRESS);
      assertThat(created.reasoning())
          .hasValueSatisfying(r -> assertThat(r.effort()).contains(ReasoningEffort.MEDIUM));
    }

    if (event.isOutputTextDelta()) {
      final var delta = event.asOutputTextDelta();
      assertThat(delta.deltaOrThrow()).isNotBlank();
    }

    if (event.isCompleted()) {
      final var completed = event.asCompleted().responseOrThrow();

      final var usage = completed.usage().orElseThrow();
      assertThat(usage.inputTokensOrThrow()).isEqualTo(17L);
      assertThat(usage.outputTokensOrThrow()).isEqualTo(195L);
      assertThat(usage.totalTokensOrThrow()).isEqualTo(212L);

      final var output = completed.outputOrThrow();
      assertThat(output).isNotNull();
      final var item1 = output.get(0);
      assertThat(item1.isReasoning()).isTrue();
      final var item2 = output.get(1);
      assertThat(item2.isMessage()).isTrue();
      assertThat(item2.asMessage().contentOrThrow()).isNotEmpty();
      final ResponseOutputMessage.Content content = item2.asMessage().contentOrThrow().get(0);
      assertThat(content.isOutputText()).isTrue();
      assertThat(content.asOutputText().textOrThrow()).contains("lemonade");
    }
  }
}
