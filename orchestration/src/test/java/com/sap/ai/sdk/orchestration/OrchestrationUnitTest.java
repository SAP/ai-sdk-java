package com.sap.ai.sdk.orchestration;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.badRequest;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.jsonResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.noContent;
import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.okXml;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static com.sap.ai.sdk.orchestration.AzureFilterThreshold.ALLOW_SAFE;
import static com.sap.ai.sdk.orchestration.AzureFilterThreshold.ALLOW_SAFE_LOW_MEDIUM;
import static com.sap.ai.sdk.orchestration.OrchestrationAiModel.GEMINI_2_5_FLASH;
import static com.sap.ai.sdk.orchestration.OrchestrationAiModel.GPT_4O;
import static com.sap.ai.sdk.orchestration.OrchestrationAiModel.GPT_5_MINI;
import static com.sap.ai.sdk.orchestration.OrchestrationAiModel.Parameter.*;
import static com.sap.ai.sdk.orchestration.PromptTemplateReference.ScopeEnum.RESOURCE_GROUP;
import static com.sap.ai.sdk.orchestration.model.AzureThreshold.NUMBER_0;
import static com.sap.ai.sdk.orchestration.model.AzureThreshold.NUMBER_4;
import static com.sap.ai.sdk.orchestration.model.AzureThreshold.NUMBER_6;
import static com.sap.ai.sdk.orchestration.model.ResponseChatMessage.RoleEnum.ASSISTANT;
import static com.sap.ai.sdk.orchestration.model.UserChatMessage.RoleEnum.USER;
import static org.apache.hc.core5.http.HttpStatus.SC_BAD_REQUEST;
import static org.apache.hc.core5.http.HttpStatus.SC_OK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonParseException;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import com.sap.ai.sdk.orchestration.model.ChatDelta;
import com.sap.ai.sdk.orchestration.model.CompletionPostRequest;
import com.sap.ai.sdk.orchestration.model.CompletionRequestConfiguration;
import com.sap.ai.sdk.orchestration.model.CompletionRequestConfigurationReferenceById;
import com.sap.ai.sdk.orchestration.model.CompletionRequestConfigurationReferenceByIdConfigRef;
import com.sap.ai.sdk.orchestration.model.CompletionRequestConfigurationReferenceByNameScenarioVersion;
import com.sap.ai.sdk.orchestration.model.CompletionRequestConfigurationReferenceByNameScenarioVersionConfigRef;
import com.sap.ai.sdk.orchestration.model.DPIEntities;
import com.sap.ai.sdk.orchestration.model.DataRepositoryType;
import com.sap.ai.sdk.orchestration.model.DocumentGroundingFilter;
import com.sap.ai.sdk.orchestration.model.ErrorResponse;
import com.sap.ai.sdk.orchestration.model.ErrorResponseError;
import com.sap.ai.sdk.orchestration.model.FilteringStreamOptions;
import com.sap.ai.sdk.orchestration.model.GenericModuleResult;
import com.sap.ai.sdk.orchestration.model.GlobalStreamOptions;
import com.sap.ai.sdk.orchestration.model.GraniteGuardian41;
import com.sap.ai.sdk.orchestration.model.GraniteGuardian41Categories;
import com.sap.ai.sdk.orchestration.model.GroundingFilterSearchConfiguration;
import com.sap.ai.sdk.orchestration.model.GroundingModuleConfig;
import com.sap.ai.sdk.orchestration.model.GroundingModuleConfigConfig;
import com.sap.ai.sdk.orchestration.model.GroundingModuleConfigConfigPlaceholders;
import com.sap.ai.sdk.orchestration.model.KeyValueListPair;
import com.sap.ai.sdk.orchestration.model.LlamaGuard38b;
import com.sap.ai.sdk.orchestration.model.ModuleResultsStreaming;
import com.sap.ai.sdk.orchestration.model.PartialOrchestrationConfig;
import com.sap.ai.sdk.orchestration.model.ResponseFormatText;
import com.sap.ai.sdk.orchestration.model.SearchDocumentKeyValueListPair;
import com.sap.ai.sdk.orchestration.model.SearchSelectOptionEnum;
import com.sap.ai.sdk.orchestration.model.UserChatMessage;
import com.sap.ai.sdk.orchestration.model.UserChatMessageContent;
import com.sap.cloud.sdk.cloudplatform.connectivity.ApacheHttpClient5Accessor;
import com.sap.cloud.sdk.cloudplatform.connectivity.ApacheHttpClient5Cache;
import com.sap.cloud.sdk.cloudplatform.connectivity.ApacheHttpClient5FactoryBuilder;
import com.sap.cloud.sdk.cloudplatform.connectivity.DefaultHttpDestination;
import io.vavr.control.Try;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import lombok.SneakyThrows;
import lombok.val;
import org.apache.hc.client5.http.classic.HttpClient;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.InputStreamEntity;
import org.apache.hc.core5.http.message.BasicClassicHttpResponse;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mockito;

/**
 * Test that queries are on the right URL, with the right headers. Also check that the received
 * response is parsed correctly in the generated client.
 */
@WireMockTest
class OrchestrationUnitTest {
  static final OrchestrationAiModel CUSTOM_GPT_4O =
      GPT_4O
          .withParam(MAX_TOKENS, 50)
          .withParam(TEMPERATURE, 0.1)
          .withParam(FREQUENCY_PENALTY, 0)
          .withParam(PRESENCE_PENALTY, 0)
          .withParam(TOP_P, 1)
          .withParam(N, 1);

  private final Function<String, InputStream> fileLoader =
      filename -> Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream(filename));
  private final Function<String, String> fileLoaderStr =
      filename ->
          Try.withResources(() -> fileLoader.apply(filename))
              .of(stream ->
                  new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8))
              .get();

  private static OrchestrationClient client;
  private static OrchestrationModuleConfig config;
  private static LocalPromptTemplate prompt;

  private static final String REQUEST_START_JSON = "{\"config\":{\"modules\":{";

  @BeforeEach
  void setup(WireMockRuntimeInfo server) {
    final DefaultHttpDestination destination =
        DefaultHttpDestination.builder(server.getHttpBaseUrl()).build();
    client = new OrchestrationClient(destination);
    config = new OrchestrationModuleConfig(CUSTOM_GPT_4O);
    prompt = PromptTemplate.create("Hello World! Why is this phrase so famous?");
    ApacheHttpClient5Accessor.setHttpClientCache(ApacheHttpClient5Cache.DISABLED);
  }

  @AfterEach
  void reset() {
    ApacheHttpClient5Accessor.setHttpClientCache(null);
    ApacheHttpClient5Accessor.setHttpClientFactory(null);
  }

  @Test
  void testCompletion() {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));
    final var result = client.chatCompletion().config(config).promptTemplate(prompt).execute();

    assertThat(result).isNotNull();
    assertThat(result.getContent()).isNotEmpty();
  }

  record Response(Integer code, String reasonPhrase) {}

  @SneakyThrows
  static void assertException(
      OrchestrationClientException e, @Nullable String errorMessage, @Nullable Response response) {

    val httpRequest = e.getHttpRequest();
    assertThat(httpRequest).isNotNull();
    assertThat(new String(httpRequest.getEntity().getContent().readAllBytes()))
        .startsWith(REQUEST_START_JSON);

    val clientError = e.getClientError();
    if (errorMessage != null) {
      assertThat(clientError).isNotNull();
      assertThat(clientError.getMessage()).isEqualTo(errorMessage);
    } else {
      assertThat(clientError).isNull();
    }

    val httpResponse = e.getHttpResponse();
    if (response != null) {
      assertThat(httpResponse).isNotNull();
      assertThat(httpResponse.getCode()).isEqualTo(response.code());
      assertThat(httpResponse.getReasonPhrase()).isEqualTo(response.reasonPhrase());
    } else {
      assertThat(httpResponse).isNull();
    }
  }

  @Test
  void testCompletionError() {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withStatus(500)
                    .withBodyFile("error500Response.json")
                    .withHeader("Content-Type", "application/json")));

    assertThatThrownBy(
            () -> client.chatCompletion().config(config).promptTemplate(prompt).execute())
        .describedAs("Server errors should be handled")
        .isInstanceOfSatisfying(
            OrchestrationClientException.class,
            e ->
                assertException(
                    e,
                    "Internal Server Error located in Masking Module - Masking",
                    new Response(500, "Server Error")))
        .hasMessage(
            "Request failed with status 500 (Server Error): Internal Server Error located in Masking Module - Masking");
  }

  @Test
  void testChatCompletionTimeoutErrorHandling() {
    stubFor(
        post(anyUrl())
            .willReturn(
                ok().withFixedDelay(122_000) // 2 minutes + 2 seconds
                    .withHeader("Content-Type", "application/json")));

    // set timeout to 1 second instead of 2 minutes to avoid waiting for the full timeout
    ApacheHttpClient5Accessor.setHttpClientFactory(destination ->
        new ApacheHttpClient5FactoryBuilder()
            .timeout(Duration.ofSeconds(1))
            .build()
            .createHttpClient(destination));

    assertThatThrownBy(
            () -> client.chatCompletion().config(config).promptTemplate(prompt).execute())
        .describedAs("Timeouts should be handled")
        .isInstanceOfSatisfying(
            OrchestrationClientException.class, e -> assertException(e, null, null))
        .hasMessageContaining(
            "Request to Orchestration service took longer than 2 minutes. Please shorten your request or use streaming.");
  }

  @Test
  void testCustomHeaders() {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var clientWithHeader = client.withHeader("Header-For-Both", "value");
    final var result =
        clientWithHeader
            .withHeader("foo", "bar")
            .chatCompletion()
            .config(config)
            .promptTemplate(prompt)
            .execute();
    assertThat(result).isNotNull();

    var streamResult =
        clientWithHeader
            .withHeader("foot", "baz")
            .chatCompletion()
            .config(config)
            .promptTemplate(prompt)
            .executeStream();
    assertThat(streamResult).isNotNull();

    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion"))
            .withHeader("Header-For-Both", equalTo("value"))
            .withHeader("foo", equalTo("bar")));
    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion"))
            .withHeader("Header-For-Both", equalTo("value"))
            .withHeader("foot", equalTo("baz")));
  }

  @Test
  void testWithHeadersAddsAllHeaders() {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var result =
        client
            .withHeaders(Map.of("x-custom-one", "value1", "x-custom-two", "value2"))
            .chatCompletion()
            .config(config)
            .promptTemplate(prompt)
            .execute();
    assertThat(result).isNotNull();

    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion"))
            .withHeader("x-custom-one", equalTo("value1"))
            .withHeader("x-custom-two", equalTo("value2")));
  }

  @Test
  void testWithHeadersCarriesOverPreviousHeaders() {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));

    client
        .withHeader("x-existing", "existing-value")
        .withHeaders(Map.of("x-new", "new-value"))
        .chatCompletion()
        .config(config)
        .promptTemplate(prompt)
        .execute();

    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion"))
            .withHeader("x-existing", equalTo("existing-value"))
            .withHeader("x-new", equalTo("new-value")));
  }

  @Test
  void testWithHeadersDoesNotMutateOriginalClient() {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));

    client.withHeaders(Map.of("x-should-not-appear", "value"));
    client.chatCompletion().config(config).promptTemplate(prompt).execute();

    verify(postRequestedFor(urlPathEqualTo("/v2/completion")).withoutHeader("x-should-not-appear"));
  }

  @Test
  void testGrounding() {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("groundingResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var documentMetadata =
        SearchDocumentKeyValueListPair.create()
            .key("document metadata")
            .value("2")
            .selectMode(List.of(SearchSelectOptionEnum.IGNORE_IF_KEY_ABSENT));
    final var databaseFilter =
        DocumentGroundingFilter.create()
            .dataRepositoryType(DataRepositoryType.VECTOR)
            .searchConfig(GroundingFilterSearchConfiguration.create().maxChunkCount(3))
            .documentMetadata(List.of(documentMetadata))
            .chunkMetadata(List.of(KeyValueListPair.create().key("chunk metadata").value("1")));
    final var groundingConfigConfig =
        GroundingModuleConfigConfig.create()
            .placeholders(
                GroundingModuleConfigConfigPlaceholders.create()
                    .input(List.of("query"))
                    .output("results"))
            .addFiltersItem(databaseFilter);
    final var groundingConfig =
        GroundingModuleConfig.create()
            .type(GroundingModuleConfig.TypeEnum.DOCUMENT_GROUNDING_SERVICE)
            .config(groundingConfigConfig);
    val maskingConfig = // optional masking configuration
        DpiMasking.anonymization()
            .withEntities(DPIEntities.SENSITIVE_DATA)
            .withMaskGroundingInput(true)
            .withAllowList(List.of("SAP", "Joule"));
    final var configWithGrounding =
        config.withGroundingConfig(groundingConfig).withMaskingConfig(maskingConfig);

    final Map<String, String> inputParams =
        Map.of("query", "String used for similarity search in database");
    final var prompt =
        PromptTemplate.create(
                Message.system("Context message with embedded grounding results. {{?results}}"))
            .withInputParameters(inputParams);

    final var response =
        client.chatCompletion().config(configWithGrounding).promptTemplate(prompt).execute();

    assertThat(response).isNotNull();
    assertThat(response.getOriginalResponse().getRequestId())
        .isEqualTo("e5d2add4-408c-4da5-84ca-1d8b0fe350c8");

    var moduleResults = response.getOriginalResponse().getIntermediateResults();
    assertThat(moduleResults).isNotNull();

    var groundingModule = moduleResults.getGrounding();
    assertThat(groundingModule).isNotNull();
    assertThat(groundingModule.getMessage()).isEqualTo("grounding result");
    assertThat(groundingModule.getData()).isNotNull();
    var groundingData =
        Map.of(
            "grounding_query",
            "grounding call",
            "grounding_result",
            "First chunk```Second chunk```Last found chunk");
    assertThat(groundingModule.getData()).isEqualTo(groundingData);

    var inputMasking = response.getOriginalResponse().getIntermediateResults().getInputMasking();
    assertThat(inputMasking.getMessage())
        .isEqualTo("Input to LLM and Grounding is masked successfully.");
    Object data = inputMasking.getData();
    assertThat(data)
        .isEqualTo(
            Map.of(
                "masked_template",
                "[{\"role\": \"user\", \"content\": \"Context message with embedded grounding results. First chunk```MASKED_SENSITIVE_DATA```Last found chunk\"}]",
                "masked_grounding_input", // maskGroundingInput: true will make this field present
                "[\"What does Joule do?\"]"));

    final String request = fileLoaderStr.apply("groundingRequest.json");
    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion")).withRequestBody(equalToJson(request)));
  }

  @Test
  void testGroundingWithConvenience() {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("groundingResponse.json")
                    .withHeader("Content-Type", "application/json")));

    var dbFilters = DocumentGroundingFilter.create().dataRepositoryType(DataRepositoryType.VECTOR);

    var groundingConfig = Grounding.create().metadataParams("foo", "bar").filters(dbFilters);
    var prompt = Grounding.createGroundingPrompt("Hello, what do you know?");
    var configWithGrounding = config.withGrounding(groundingConfig);

    final var response =
        client.chatCompletion().config(configWithGrounding).promptTemplate(prompt).execute();

    final String request = fileLoaderStr.apply("groundingRequestMetadata.json");
    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion")).withRequestBody(equalToJson(request)));
  }

  @Test
  void testGroundingWithHelpSapCom() {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("groundingHelpSapComResponse.json")
                    .withHeader("Content-Type", "application/json")));
    val groundingHelpSapCom =
        DocumentGroundingFilter.create().dataRepositoryType(DataRepositoryType.HELP_SAP_COM);
    val groundingConfig = Grounding.create().filters(groundingHelpSapCom);
    val configWithGrounding = config.withGrounding(groundingConfig);

    val prompt = Grounding.createGroundingPrompt("What is a fuzzy search?");
    val response =
        client.chatCompletion().config(configWithGrounding).promptTemplate(prompt).execute();

    assertThat(
            response
                .getOriginalResponse()
                .getIntermediateResults()
                .getGrounding()
                .getData()
                .toString())
        .contains(
            "A fuzzy search is a search technique that is designed to be fast and tolerant of errors");
    assertThat(response.getContent()).startsWith("A fuzzy search is a search technique");

    final String request = fileLoaderStr.apply("groundingHelpSapComRequest.json");
    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion"))
            .withRequestBody(equalToJson(request, true, true)));
  }

  @Test
  void testTemplating() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var template = new UserMessage("{{?input}}");
    final var inputParams =
        Map.of("input", "Reply with 'Orchestration Service is working!' in German");

    final var result =
        client
            .chatCompletion()
            .config(config)
            .promptTemplate(PromptTemplate.create(template).withInputParameters(inputParams))
            .execute();

    final var response = result.getOriginalResponse();
    assertThat(response.getRequestId()).isEqualTo("26ea36b5-c196-4806-a9a6-a686f0c6ad91");
    final var messageList = result.getAllMessages();

    assertThat(((TextItem) messageList.get(0).content().items().get(0)).text())
        .isEqualTo("You are a multi language translator");
    assertThat(messageList.get(0).role()).isEqualTo("system");
    assertThat(((TextItem) messageList.get(1).content().items().get(0)).text())
        .isEqualTo("Reply with 'Orchestration Service is working!' in German");
    assertThat(messageList.get(1).role()).isEqualTo("user");
    assertThat(((TextItem) messageList.get(2).content().items().get(0)).text())
        .isEqualTo("Orchestration Service funktioniert!");
    assertThat(messageList.get(2).role()).isEqualTo("assistant");

    var llm = response.getIntermediateResults().getLlm();
    assertThat(llm).isNotNull();
    assertThat(llm.getId()).isEqualTo("chatcmpl-9lzPV4kLrXjFckOp2yY454wksWBoj");
    assertThat(llm.getObject()).isEqualTo("chat.completion");
    assertThat(llm.getCreated()).isEqualTo(1721224505);
    assertThat(llm.getModel()).isEqualTo("gpt-35-turbo-16k");
    var choices = llm.getChoices();
    assertThat(choices.get(0).getIndex()).isZero();
    assertThat(choices.get(0).getMessage().getContent())
        .isEqualTo("Le service d'orchestration fonctionne!");
    assertThat(choices.get(0).getMessage().getRole()).isEqualTo(ASSISTANT);
    assertThat(choices.get(0).getFinishReason()).isEqualTo("stop");
    var usage = result.getTokenUsage();
    assertThat(usage.getCompletionTokens()).isEqualTo(7);
    assertThat(usage.getPromptTokens()).isEqualTo(19);
    assertThat(usage.getTotalTokens()).isEqualTo(26);
    var orchestrationResult = response.getFinalResult();
    assertThat(orchestrationResult.getId()).isEqualTo("chatcmpl-9lzPV4kLrXjFckOp2yY454wksWBoj");
    assertThat(orchestrationResult.getObject()).isEqualTo("chat.completion");
    assertThat(orchestrationResult.getCreated()).isEqualTo(1721224505);
    assertThat(orchestrationResult.getModel()).isEqualTo("gpt-35-turbo-16k");
    choices = orchestrationResult.getChoices();
    assertThat(choices.get(0).getIndex()).isZero();
    assertThat(choices.get(0).getMessage().getContent())
        .isEqualTo("Le service d'orchestration fonctionne!");
    assertThat(choices.get(0).getMessage().getRole()).isEqualTo(ASSISTANT);
    assertThat(choices.get(0).getFinishReason()).isEqualTo("stop");
    usage = result.getTokenUsage();
    assertThat(usage.getCompletionTokens()).isEqualTo(7);
    assertThat(usage.getPromptTokens()).isEqualTo(19);
    assertThat(usage.getTotalTokens()).isEqualTo(26);

    // verify that null fields are absent from the sent request
    final String request = fileLoaderStr.apply("templatingRequest.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request)));
  }

  @Test
  void testBadRequest() {
    stubFor(
        post(anyUrl())
            .willReturn(
                jsonResponse(
                    """
                    { "error":
                      {
                        "request_id": "51043a32-01f5-429a-b0e7-3a99432e43a4",
                        "code": 400,
                        "message": "Missing required parameters: ['input']",
                        "location": "Module: Templating",
                        "intermediate_results": {}
                      }
                    }
                    """,
                    SC_BAD_REQUEST)));

    assertThatThrownBy(
            () -> client.chatCompletion().config(config).promptTemplate(prompt).execute())
        .isInstanceOfSatisfying(
            OrchestrationClientException.class,
            e -> {
              assertThat(e.getMessage())
                  .isEqualTo(
                      "Request failed with status 400 (Bad Request): Missing required parameters: ['input']");
              assertThat(e.getErrorResponseStreaming()).isNull();
              assertThat(e.getErrorResponse()).isNotNull();
              val error = ((ErrorResponseError.InnerError) e.getErrorResponse().getError()).value();
              assertThat(error.getMessage()).isEqualTo("Missing required parameters: ['input']");
              assertThat(error.getCode()).isEqualTo(SC_BAD_REQUEST);
              assertThat(error.getRequestId()).isEqualTo("51043a32-01f5-429a-b0e7-3a99432e43a4");
              assertThat(error.getLocation()).isEqualTo("Module: Templating");
              assertException(
                  e, "Missing required parameters: ['input']", new Response(400, "Bad Request"));
            });
  }

  @Test
  void filteringLoose() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("filteringLooseResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var azureFilter =
        new AzureContentFilter()
            .hate(ALLOW_SAFE_LOW_MEDIUM)
            .selfHarm(ALLOW_SAFE_LOW_MEDIUM)
            .sexual(ALLOW_SAFE_LOW_MEDIUM)
            .violence(ALLOW_SAFE_LOW_MEDIUM)
            .protectedMaterialCode(false);

    final var llamaFilter = new LlamaGuardFilter().config(LlamaGuard38b.create().selfHarm(true));

    client
        .chatCompletion()
        .config(
            config.withInputFiltering(azureFilter, llamaFilter).withOutputFiltering(azureFilter))
        .promptTemplate(prompt)
        .execute();
    // the result is asserted in the verify step below

    // verify that null fields are absent from the sent request
    final String request = fileLoaderStr.apply("filteringLooseRequest.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request, true, true)));
  }

  @Test
  void filteringLooseStream() throws IOException {
    final var res = new String(fileLoader.apply("streamChatCompletion.txt").readAllBytes());
    stubFor(
        post(anyUrl())
            .willReturn(aResponse().withBody(res).withHeader("Content-Type", "application/json")));

    final var azureFilter =
        new AzureContentFilter()
            .hate(ALLOW_SAFE_LOW_MEDIUM)
            .selfHarm(ALLOW_SAFE_LOW_MEDIUM)
            .sexual(ALLOW_SAFE_LOW_MEDIUM)
            .violence(ALLOW_SAFE_LOW_MEDIUM)
            .protectedMaterialCode(false);

    final var llamaFilter = new LlamaGuardFilter().config(LlamaGuard38b.create().selfHarm(true));

    OrchestrationModuleConfig myConfig =
        config
            .withInputFiltering(azureFilter, llamaFilter)
            .withOutputFiltering(azureFilter)
            .withOutputFilteringStreamOptions(FilteringStreamOptions.create().overlap(1_000));

    Stream<String> result =
        client.chatCompletion().config(myConfig).promptTemplate(prompt).executeStream();
    assertThat(result).containsExactly("", "Sure", "!");
    // the result is asserted in the verify step below

    // verify that null fields are absent from the sent request
    final String request = fileLoaderStr.apply("filteringLooseRequestStream.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request, true, false)));
  }

  @Test
  void convenienceConfig() {
    final var azureFilter = new AzureContentFilter().hate(ALLOW_SAFE_LOW_MEDIUM);

    OrchestrationModuleConfig myConfig =
        config
            .withOutputFiltering(azureFilter)
            .withOutputFilteringStreamOptions(FilteringStreamOptions.create().overlap(1_000));
    OrchestrationModuleConfig myConfig2 =
        config
            .withOutputFiltering(azureFilter)
            .withStreamConfig(new OrchestrationStreamConfig().withFilterOverlap(1_000));
    assertThat(myConfig).isEqualTo(myConfig2);

    OrchestrationModuleConfig myConfig3 =
        config
            .withOutputFiltering(azureFilter)
            .withStreamConfig(
                new OrchestrationStreamConfig().withFilterOverlap(1_000).withChunkSize(10));
    assertThat(myConfig2).isNotEqualTo(myConfig3);
  }

  @Test
  void inputFilteringStrict() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("strictInputFilterResponse.json")
                    .withHeader("Content-Type", "application/json")
                    .withStatus(SC_BAD_REQUEST)));

    final var azureFilter =
        new AzureContentFilter()
            .hate(ALLOW_SAFE)
            .selfHarm(ALLOW_SAFE)
            .sexual(ALLOW_SAFE)
            .violence(ALLOW_SAFE);

    final var llamaFilter =
        new LlamaGuardFilter().config(LlamaGuard38b.create().violentCrimes(true));
    final var configWithFilter = config.withInputFiltering(azureFilter, llamaFilter);

    assertThatThrownBy(
            () -> client.chatCompletion().config(configWithFilter).promptTemplate(prompt).execute())
        .isInstanceOfSatisfying(
            OrchestrationFilterException.Input.class,
            e -> {
              assertThat(e.getMessage())
                  .isEqualTo(
                      "Request failed with status 400 (Bad Request): 400 - Filtering Module - Input Filter: Prompt filtered due to safety violations. Please modify the prompt and try again.");
              assertThat(e.getStatusCode()).isEqualTo(SC_BAD_REQUEST);
              assertThat(e.getFilterDetails())
                  .isEqualTo(
                      Map.of(
                          "azure_content_safety",
                              Map.of(
                                  "Hate", 6,
                                  "SelfHarm", 0,
                                  "Sexual", 0,
                                  "Violence", 6,
                                  "userPromptAnalysis", Map.of("attackDetected", false)),
                          "llama_guard_3_8b", Map.of("violent_crimes", true)));

              final var errorResponse = e.getErrorResponse();
              assertThat(errorResponse).isNotNull();
              assertThat(errorResponse).isInstanceOf(ErrorResponse.class);
              val error = ((ErrorResponseError.InnerError) errorResponse.getError()).value();
              assertThat(error.getCode()).isEqualTo(SC_BAD_REQUEST);
              assertThat(error.getMessage())
                  .isEqualTo(
                      "400 - Filtering Module - Input Filter: Prompt filtered due to safety violations. Please modify the prompt and try again.");

              assertThat(e.getAzureContentSafetyInput()).isNotNull();
              assertThat(e.getAzureContentSafetyInput().getHate()).isEqualTo(NUMBER_6);
              assertThat(e.getAzureContentSafetyInput().getSelfHarm()).isEqualTo(NUMBER_0);
              assertThat(e.getAzureContentSafetyInput().getSexual()).isEqualTo(NUMBER_0);
              assertThat(e.getAzureContentSafetyInput().getViolence()).isEqualTo(NUMBER_6);

              assertThat(e.getLlamaGuard38b()).isNotNull();
              assertThat(e.getLlamaGuard38b().isViolentCrimes()).isTrue();
              assertException(
                  e,
                  "400 - Filtering Module - Input Filter: Prompt filtered due to safety violations. Please modify the prompt and try again.",
                  new Response(SC_BAD_REQUEST, "Bad Request"));
            });
  }

  @Test
  void outputFilteringStrict() {
    stubFor(post(anyUrl()).willReturn(aResponse().withBodyFile("outputFilteringStrict.json")));

    final var azureFilter =
        new AzureContentFilter()
            .hate(ALLOW_SAFE)
            .selfHarm(ALLOW_SAFE)
            .sexual(ALLOW_SAFE)
            .violence(ALLOW_SAFE)
            .protectedMaterialCode(true);

    final var llamaFilter =
        new LlamaGuardFilter().config(LlamaGuard38b.create().violentCrimes(true));
    final var configWithFilter = config.withOutputFiltering(azureFilter, llamaFilter);

    assertThatThrownBy(
            client.chatCompletion().config(configWithFilter).promptTemplate(prompt).execute()
                ::getContent)
        .isInstanceOfSatisfying(
            OrchestrationFilterException.Output.class,
            e -> {
              assertThat(e.getMessage()).isEqualTo("Content filter filtered the output.");
              assertThat(e.getFilterDetails())
                  .isEqualTo(
                      Map.of(
                          "index",
                          0,
                          "azure_content_safety",
                          Map.of(
                              "Hate", 6,
                              "SelfHarm", 0,
                              "Sexual", 0,
                              "Violence", 6,
                              "ProtectedMaterialCode", false),
                          "llama_guard_3_8b",
                          Map.of("violent_crimes", true)));
              assertThat(e.getErrorResponse()).isNull();
              assertThat(e.getStatusCode()).isNull();

              assertThat(e.getAzureContentSafetyOutput()).isNotNull();
              assertThat(e.getAzureContentSafetyOutput().getHate()).isEqualTo(NUMBER_6);
              assertThat(e.getAzureContentSafetyOutput().getSelfHarm()).isEqualTo(NUMBER_0);
              assertThat(e.getAzureContentSafetyOutput().getSexual()).isEqualTo(NUMBER_0);
              assertThat(e.getAzureContentSafetyOutput().getViolence()).isEqualTo(NUMBER_6);
              assertThat(e.getAzureContentSafetyOutput().isProtectedMaterialCode()).isFalse();

              assertThat(e.getLlamaGuard38b()).isNotNull();
              assertThat(e.getLlamaGuard38b().isViolentCrimes()).isTrue();
            });
  }

  @Test
  void messagesHistory() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final List<Message> messagesHistory =
        List.of(
            new UserMessage("What is the capital of France?"),
            new AssistantMessage(
                new MessageContent(
                    List.of(
                        new TextItem("The capital of France is Paris."),
                        new TextItem("Paris is known for its art, fashion, and culture.")))));
    final var message = new UserMessage("What is the typical food there?");

    prompt = PromptTemplate.create(message).withMessageHistory(messagesHistory);

    final var result = client.chatCompletion().config(config).promptTemplate(prompt).execute();

    assertThat(result.getOriginalResponse().getRequestId())
        .isEqualTo("26ea36b5-c196-4806-a9a6-a686f0c6ad91");

    // verify that the history is sent correctly
    final String requestBody = fileLoaderStr.apply("messagesHistoryRequest.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(requestBody)));
  }

  @Test
  void maskingPseudonymization() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("maskingResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var maskingConfig = DpiMasking.pseudonymization().withEntities(DPIEntities.PHONE);

    final var result =
        client
            .chatCompletion()
            .config(config.withMaskingConfig(maskingConfig))
            .promptTemplate(prompt)
            .execute();
    final var response = result.getOriginalResponse();

    assertThat(response).isNotNull();
    GenericModuleResult inputMasking = response.getIntermediateResults().getInputMasking();
    assertThat(inputMasking).isNotNull();
    assertThat(inputMasking.getMessage()).isEqualTo("Input to LLM is masked successfully.");
    assertThat(inputMasking.getData()).isNotNull();
    assertThat(result.getContent()).contains("Hi Mallory");

    // verify that the request is sent correctly
    final String request = fileLoaderStr.apply("maskingRequest.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request, true, true)));
  }

  private static Runnable[] errorHandlingCalls() {
    return new Runnable[] {
      () ->
          client
              .chatCompletion()
              .config(config)
              .promptTemplate(PromptTemplate.create(""))
              .execute(),
      () ->
          client
              .chatCompletion()
              .config(config)
              .promptTemplate(PromptTemplate.create(""))
              .executeStream()
              // the stream needs to be consumed to parse the response
              .forEach(System.out::println)
    };
  }

  @ParameterizedTest
  @MethodSource("errorHandlingCalls")
  void testErrorHandling(@Nonnull final Runnable request) {
    stubFor(
        post(anyUrl())
            .inScenario("Errors")
            .whenScenarioStateIs(Scenario.STARTED)
            .willReturn(serverError())
            .willSetStateTo("1"));
    stubFor(
        post(anyUrl())
            .inScenario("Errors")
            .whenScenarioStateIs("1")
            .willReturn(
                badRequest()
                    .withHeader("Content-Type", "application/json")
                    .withBodyFile("errorResponse.json"))
            .willSetStateTo("2"));
    stubFor(
        post(anyUrl())
            .inScenario("Errors")
            .whenScenarioStateIs("2")
            .willReturn(
                badRequest()
                    .withBody("{ broken json")
                    .withHeader("Content-type", "application/json"))
            .willSetStateTo("3"));
    stubFor(
        post(anyUrl())
            .inScenario("Errors")
            .whenScenarioStateIs("3")
            .willReturn(okXml("<xml/>"))
            .willSetStateTo("4"));
    stubFor(post(anyUrl()).inScenario("Errors").whenScenarioStateIs("4").willReturn(noContent()));

    final var softly = new SoftAssertions();

    softly
        .assertThatThrownBy(request::run)
        .describedAs("Server errors should be handled")
        .isExactlyInstanceOf(OrchestrationClientException.class)
        .hasMessageContaining("500");

    softly
        .assertThatThrownBy(request::run)
        .describedAs("Error objects from Orchestration should be interpreted")
        .isExactlyInstanceOf(OrchestrationClientException.class)
        .hasMessageContaining("'config' is a required property");

    softly
        .assertThatThrownBy(request::run)
        .describedAs("Failures while parsing error message should be handled")
        .isExactlyInstanceOf(OrchestrationClientException.class)
        .hasMessageContaining("400")
        .extracting(e -> e.getSuppressed()[0])
        .isInstanceOf(JsonParseException.class);

    softly
        .assertThatThrownBy(request::run)
        .describedAs("Non-JSON responses should be handled")
        .isExactlyInstanceOf(OrchestrationClientException.class)
        .hasMessageContaining("Failed to parse");

    softly
        .assertThatThrownBy(request::run)
        .describedAs("Empty responses should be handled")
        .isExactlyInstanceOf(OrchestrationClientException.class)
        .hasMessageContaining("HTTP Response is empty");

    softly.assertAll();
  }

  @Test
  void testThrowsOnContentFilter() {
    var execution =
        spy(
            client
                .chatCompletion()
                .lowLevel()
                .request(OrchestrationClient.toCompletionPostRequest(prompt, config)));

    var deltaWithContentFilter = mock(OrchestrationChatCompletionDelta.class);
    when(deltaWithContentFilter.getFinishReason()).thenReturn("content_filter");

    var moduleResults = mock(ModuleResultsStreaming.class);
    when(deltaWithContentFilter.getIntermediateResults()).thenReturn(moduleResults);

    var outputFiltering = mock(GenericModuleResult.class);
    when(moduleResults.getOutputFiltering()).thenReturn(outputFiltering);

    var filterData =
        Map.of(
            "choices", List.of(Map.of("azure_content_safety", Map.of("hate", 0, "self_harm", 0))));
    when(outputFiltering.getData()).thenReturn(filterData);

    doReturn(Stream.of(deltaWithContentFilter)).when(execution).executeStreamDeltas();

    // this must not throw, since the stream is lazily evaluated
    try (var stream = execution.executeStream()) {
      assertThatThrownBy(stream::toList)
          .isInstanceOf(OrchestrationFilterException.Output.class)
          .hasMessage("Content filter filtered the output.")
          .extracting(e -> ((OrchestrationFilterException.Output) e).getFilterDetails())
          .isEqualTo(Map.of("azure_content_safety", Map.of("hate", 0, "self_harm", 0)));
    }
  }

  @Test
  void streamChatCompletionOutputFilterErrorHandling() throws IOException {
    try (var inputStream = spy(fileLoader.apply("streamChatCompletionOutputFilter.txt"))) {

      final var httpClient = mock(HttpClient.class);
      ApacheHttpClient5Accessor.setHttpClientFactory(destination -> httpClient);

      // Create a mock response
      final var mockResponse = new BasicClassicHttpResponse(200, "OK");
      final var inputStreamEntity = new InputStreamEntity(inputStream, ContentType.TEXT_PLAIN);
      mockResponse.setEntity(inputStreamEntity);
      mockResponse.setHeader("Content-Type", "text/event-stream");

      // Configure the HttpClient mock to return the mock response
      doReturn(mockResponse).when(httpClient).executeOpen(any(), any(), any());

      try (Stream<String> stream =
          client.chatCompletion().config(config).promptTemplate(prompt).executeStream()) {
        assertThatThrownBy(() -> stream.forEach(System.out::println))
            .hasMessage("Content filter filtered the output.")
            .isInstanceOfSatisfying(
                OrchestrationFilterException.Output.class,
                e -> {
                  assertThat(e.getErrorResponse()).isNull();
                  assertThat(e.getErrorResponseStreaming()).isNull();
                  assertThat(e.getStatusCode()).isNull();

                  assertThat(e.getFilterDetails())
                      .isEqualTo(
                          Map.of(
                              "index",
                              0,
                              "azure_content_safety",
                              Map.of("Hate", 0, "SelfHarm", 0, "Sexual", 0, "Violence", 4)));

                  assertThat(e.getAzureContentSafetyOutput()).isNotNull();
                  assertThat(e.getAzureContentSafetyOutput().getHate()).isEqualTo(NUMBER_0);
                  assertThat(e.getAzureContentSafetyOutput().getSelfHarm()).isEqualTo(NUMBER_0);
                  assertThat(e.getAzureContentSafetyOutput().getSexual()).isEqualTo(NUMBER_0);
                  assertThat(e.getAzureContentSafetyOutput().getViolence()).isEqualTo(NUMBER_4);
                });
      }

      Mockito.verify(inputStream, times(1)).close();
    }
  }

  @Test
  void testStreamingErrorHandlingBadRequest() throws IOException {
    try (var inputStream = fileLoader.apply("streamError.txt")) {
      final var httpClient = mock(HttpClient.class);
      ApacheHttpClient5Accessor.setHttpClientFactory(destination -> httpClient);

      // Create a mock response
      final var mockResponse = new BasicClassicHttpResponse(200, "OK");
      final var inputStreamEntity = new InputStreamEntity(inputStream, ContentType.TEXT_PLAIN);
      mockResponse.setEntity(inputStreamEntity);
      mockResponse.setHeader("Content-Type", "text/event-stream");

      // Configure the HttpClient mock to return the mock response
      doReturn(mockResponse).when(httpClient).executeOpen(any(), any(), any());

      val wrongConfig =
          new OrchestrationModuleConfig(GPT_5_MINI.withVersion("wrong-version"))
              .withInputFiltering(new AzureContentFilter().hate(AzureFilterThreshold.ALLOW_SAFE));
      val prompt = PromptTemplate.create("HelloWorld!");

      assertThatThrownBy(() ->
              client
                  .chatCompletion()
                  .config(wrongConfig)
                  .promptTemplate(prompt)
                  .executeStream()
                  .forEach(System.out::println))
          .isExactlyInstanceOf(OrchestrationClientException.class)
          .hasMessageContaining("400")
          .hasMessageContaining("Model gpt-5 in version wrong-version not found.");
    }
  }

  @Test
  void streamChatCompletionDeltas() throws IOException {
    try (var inputStream = spy(fileLoader.apply("streamChatCompletion.txt"))) {

      final var httpClient = mock(HttpClient.class);
      ApacheHttpClient5Accessor.setHttpClientFactory(destination -> httpClient);

      // Create a mock response
      final var mockResponse = new BasicClassicHttpResponse(200, "OK");
      final var inputStreamEntity = new InputStreamEntity(inputStream, ContentType.TEXT_PLAIN);
      mockResponse.setEntity(inputStreamEntity);
      mockResponse.setHeader("Content-Type", "text/event-stream");

      // Configure the HttpClient mock to return the mock response
      doReturn(mockResponse).when(httpClient).executeOpen(any(), any(), any());

      var prompt =
          PromptTemplate.create("Can you give me the first 100 numbers of the Fibonacci sequence?");
      var request = OrchestrationClient.toCompletionPostRequest(prompt, config);

      try (Stream<OrchestrationChatCompletionDelta> stream =
          client.chatCompletion().lowLevel().request(request).executeStreamDeltas()) {
        var deltaList = stream.toList();

        assertThat(deltaList).hasSize(3);
        // the first delta doesn't have any content
        assertThat(deltaList.get(0).getDeltaContent()).isEqualTo("");
        assertThat(deltaList.get(1).getDeltaContent()).isEqualTo("Sure");
        assertThat(deltaList.get(2).getDeltaContent()).isEqualTo("!");

        assertThat(deltaList.get(0).getRequestId())
            .isEqualTo("5bd87b41-6368-4c18-aaae-47ab82e9475b");
        assertThat(deltaList.get(1).getRequestId())
            .isEqualTo("5bd87b41-6368-4c18-aaae-47ab82e9475b");
        assertThat(deltaList.get(2).getRequestId())
            .isEqualTo("5bd87b41-6368-4c18-aaae-47ab82e9475b");

        assertThat(deltaList.get(0).getFinishReason()).isEqualTo("");
        assertThat(deltaList.get(1).getFinishReason()).isEqualTo("");
        assertThat(deltaList.get(2).getFinishReason()).isEqualTo("stop");

        // should be of type LLMModuleResultStreaming, will be fixed with a discriminator
        var result0 = deltaList.get(0).getFinalResult();
        var result1 = deltaList.get(1).getFinalResult();
        var result2 = deltaList.get(2).getFinalResult();

        assertThat(result0.getSystemFingerprint()).isEmpty();
        assertThat(result0.getId()).isEmpty();
        assertThat(result0.getCreated()).isEqualTo(0);
        assertThat(result0.getModel()).isEmpty();
        assertThat(result0.getObject()).isEmpty();
        // BUG: usage is absent from the request
        assertThat(result0.getUsage()).isNull();
        assertThat(result0.getChoices()).hasSize(1);
        final var choices0 = result0.getChoices().get(0);
        assertThat(choices0.getIndex()).isEqualTo(0);
        assertThat(choices0.getFinishReason()).isEmpty();
        assertThat(choices0.toMap().get("delta")).isNotNull();
        // this should be getDelta(), only when the result is of type LLMModuleResultStreaming
        final ChatDelta message0 = choices0.getDelta();
        assertThat(message0.getRole()).isEqualTo("");
        assertThat(message0.getContent()).isEqualTo("");
        final var templating = deltaList.get(0).getIntermediateResults().getTemplating();
        assertThat(templating).hasSize(1);

        final var templateItem = (UserChatMessage) templating.get(0);
        assertThat(templateItem.getRole()).isEqualTo(USER);
        assertThat(((UserChatMessageContent.InnerString) templateItem.getContent()).value())
            .isEqualTo("Hello world! Why is this phrase so famous?");

        assertThat(result1.getSystemFingerprint()).isEqualTo("fp_808245b034");
        assertThat(result1.getId()).isEqualTo("chatcmpl-AYZSQQwWv7ajJsyDBpMG4X01BBJxq");
        assertThat(result1.getCreated()).isEqualTo(1732802814);
        assertThat(result1.getModel()).isEqualTo("gpt-35-turbo");
        assertThat(result1.getObject()).isEqualTo("chat.completion.chunk");
        assertThat(result1.getUsage()).isNull();
        assertThat(result1.getChoices()).hasSize(1);
        final var choices1 = result1.getChoices().get(0);
        assertThat(choices1.getIndex()).isEqualTo(0);
        assertThat(choices1.getFinishReason()).isEmpty();
        assertThat(choices1.toMap().get("delta")).isNotNull();
        final ChatDelta message1 = choices1.getDelta();
        assertThat(message1.getRole()).isEqualTo("assistant");
        assertThat(message1.getContent()).isEqualTo("Sure");

        assertThat(result2.getSystemFingerprint()).isEqualTo("fp_808245b034");
        assertThat(result2.getId()).isEqualTo("chatcmpl-AYZSQQwWv7ajJsyDBpMG4X01BBJxq");
        assertThat(result2.getCreated()).isEqualTo(1732802814);
        assertThat(result2.getModel()).isEqualTo("gpt-35-turbo");
        assertThat(result2.getObject()).isEqualTo("chat.completion.chunk");
        assertThat(result2.getUsage()).isNull();
        assertThat(result2.getChoices()).hasSize(1);
        final var choices2 = result2.getChoices().get(0);
        assertThat(choices2.getIndex()).isEqualTo(0);
        assertThat(choices2.getFinishReason()).isEqualTo("stop");
        // this should be getDelta(), only when the result is of type LLMModuleResultStreaming
        assertThat(choices2.toMap().get("delta")).isNotNull();
        final ChatDelta message2 = choices2.getDelta();
        assertThat(message2.getRole()).isEqualTo("assistant");
        assertThat(message2.getContent()).isEqualTo("!");
      }
      Mockito.verify(inputStream, times(1)).close();
    }
  }

  private static Stream<CompletionPostRequest> streamChatCompletionDeltasRequests() {
    var localConfig = new OrchestrationModuleConfig(CUSTOM_GPT_4O);
    var localPrompt = PromptTemplate.create("Hello World! Why is this phrase so famous?");
    var requestConfig = OrchestrationClient.toCompletionPostRequest(localPrompt, localConfig);
    var requestById =
        CompletionRequestConfigurationReferenceById.create()
            .configRef(CompletionRequestConfigurationReferenceByIdConfigRef.create().id("test-id"))
            .config(PartialOrchestrationConfig.create());
    var requestByNSV =
        CompletionRequestConfigurationReferenceByNameScenarioVersion.create()
            .configRef(
                CompletionRequestConfigurationReferenceByNameScenarioVersionConfigRef.create()
                    .scenario("scenario")
                    .name("name")
                    .version("0.0.1"))
            .config(PartialOrchestrationConfig.create());
    return Stream.of(requestConfig, requestById, requestByNSV);
  }

  @ParameterizedTest
  @MethodSource("streamChatCompletionDeltasRequests")
  void testEnableStreamingOnAllRequestTypes(@Nonnull final CompletionPostRequest request)
      throws IOException {
    var before = OrchestrationClient.JACKSON.writeValueAsString(request);
    stubFor(
        post("/v2/completion")
            .willReturn(
                aResponse()
                    .withBody(fileLoaderStr.apply("streamChatCompletion.txt"))
                    .withHeader("Content-Type", "text/event-stream")));
    try (var stream = client.chatCompletion().lowLevel().request(request).executeStreamDeltas()) {
      assertThat(stream.toList()).hasSize(3);
    }
    assertThat(OrchestrationClient.JACKSON.writeValueAsString(request)).isEqualTo(before);
    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion"))
            .withRequestBody(matchingJsonPath("$.config.stream.enabled", equalTo("true"))));
  }

  @ParameterizedTest
  @MethodSource("streamChatCompletionDeltasRequests")
  void testEnableStreamingPreservesExistingStreamOptions(
      @Nonnull final CompletionPostRequest request) {
    var existingStream =
        GlobalStreamOptions.create().enabled(false).chunkSize(42).delimiters(List.of("\n"));
    existingStream.setCustomField("custom_option", "preserved");
    if (request instanceof CompletionRequestConfiguration r) {
      r.getConfig().setStream(existingStream);
    } else if (request instanceof CompletionRequestConfigurationReferenceById r) {
      r.getConfig().setStream(existingStream);
    } else if (request instanceof CompletionRequestConfigurationReferenceByNameScenarioVersion r) {
      r.getConfig().setStream(existingStream);
    }

    stubFor(
        post("/v2/completion")
            .willReturn(
                aResponse()
                    .withBody(fileLoaderStr.apply("streamChatCompletion.txt"))
                    .withHeader("Content-Type", "text/event-stream")));
    try (var stream = client.chatCompletion().lowLevel().request(request).executeStreamDeltas()) {
      stream.toList();
    }

    assertThat(existingStream.isEnabled()).isFalse();
    assertThat(existingStream.getChunkSize()).isEqualTo(42);
    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion"))
            .withRequestBody(matchingJsonPath("$.config.stream.enabled", equalTo("true")))
            .withRequestBody(matchingJsonPath("$.config.stream.chunk_size", equalTo("42")))
            .withRequestBody(matchingJsonPath("$.config.stream.delimiters[0]", equalTo("\n")))
            .withRequestBody(
                matchingJsonPath("$.config.stream.custom_option", equalTo("preserved"))));
  }

  @Test
  void testStreamChatCompletionDeltasThrowsOnUnsupportedRequestType() {
    final CompletionPostRequest unknownRequest = new CompletionPostRequest() {};
    assertThatThrownBy(
            () -> client.chatCompletion().lowLevel().request(unknownRequest).executeStreamDeltas())
        .isExactlyInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Unsupported request type");
  }

  @Test
  void testLowLevelCompletion() {
    stubFor(
        post("/v2/completion")
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));
    var request = OrchestrationClient.toCompletionPostRequest(prompt, config);
    request.setCustomField("custom_request_option", "preserved");
    var response =
        client
            .withHeader("X-Custom", "completion")
            .chatCompletion()
            .lowLevel()
            .request(request)
            .execute();
    assertThat(response.getFinalResult()).isNotNull();
    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion"))
            .withHeader("X-Custom", equalTo("completion"))
            .withRequestBody(matchingJsonPath("$.custom_request_option", equalTo("preserved"))));
  }

  @ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(booleans = {false, true})
  void testDetailedStreamsRetainContentFilterReason(boolean lowLevel) {
    stubFor(
        post("/v2/completion")
            .willReturn(
                aResponse()
                    .withBody(fileLoaderStr.apply("streamChatCompletionOutputFilter.txt"))
                    .withHeader("Content-Type", "text/event-stream")));
    try (var stream =
        lowLevel
            ? client
                .chatCompletion()
                .lowLevel()
                .request(OrchestrationClient.toCompletionPostRequest(prompt, config))
                .executeStreamDeltas()
            : client.chatCompletion().config(config).promptTemplate(prompt).executeStreamDeltas()) {
      assertThat(stream.toList())
          .anySatisfy(delta -> assertThat(delta.getFinishReason()).isEqualTo("content_filter"));
    }
  }

  @Test
  void testStreamingThenRegularExecutionDoesNotLeakStreamOptions() {
    stubFor(
        post("/v2/completion")
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));
    stubFor(
        post("/v2/completion")
            .withRequestBody(matchingJsonPath("$.config.stream.enabled", equalTo("true")))
            .willReturn(
                aResponse()
                    .withBody(fileLoaderStr.apply("streamChatCompletion.txt"))
                    .withHeader("Content-Type", "text/event-stream")));
    var sharedConfig = config.withStreamConfig(new OrchestrationStreamConfig().withChunkSize(42));
    var options = sharedConfig.getGlobalStreamOptions().enabled(false);
    var execution = client.chatCompletion().config(sharedConfig).promptTemplate(prompt);
    try (var stream = execution.executeStream()) {
      assertThat(stream.toList()).contains("Sure", "!");
    }
    assertThat(execution.execute().getContent()).isNotEmpty();
    assertThat(
            client
                .chatCompletion()
                .config(sharedConfig)
                .promptTemplate(prompt)
                .execute()
                .getContent())
        .isNotEmpty();
    assertThat(options.isEnabled()).isFalse();
    assertThat(options.getChunkSize()).isEqualTo(42);
  }

  @ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(booleans = {false, true})
  void testLowLevelStreamingThenRegularExecution(boolean byId) {
    stubFor(
        post("/v2/completion")
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));
    stubFor(
        post("/v2/completion")
            .withRequestBody(matchingJsonPath("$.config.stream.enabled", equalTo("true")))
            .willReturn(
                aResponse()
                    .withBody(fileLoaderStr.apply("streamChatCompletion.txt"))
                    .withHeader("Content-Type", "text/event-stream")));
    CompletionPostRequest request =
        byId
            ? CompletionRequestConfigurationReferenceById.create()
                .configRef(
                    CompletionRequestConfigurationReferenceByIdConfigRef.create().id("test-id"))
            : CompletionRequestConfigurationReferenceByNameScenarioVersion.create()
                .configRef(
                    CompletionRequestConfigurationReferenceByNameScenarioVersionConfigRef.create()
                        .scenario("scenario")
                        .name("name")
                        .version("0.0.1"));
    var execution = client.chatCompletion().lowLevel().request(request);
    try (var stream = execution.executeStreamDeltas()) {
      assertThat(stream.toList()).hasSize(3);
    }
    if (request instanceof CompletionRequestConfigurationReferenceById r) {
      assertThat(r.getConfig()).isNull();
    } else if (request instanceof CompletionRequestConfigurationReferenceByNameScenarioVersion r) {
      assertThat(r.getConfig()).isNull();
    }
    assertThat(execution.execute().getFinalResult()).isNotNull();
    var reference =
        byId
            ? OrchestrationConfigReference.fromId("test-id")
            : OrchestrationConfigReference.fromScenario("scenario")
                .name("name")
                .version("0.0.1")
                .andInputParameters(Map.of());
    var highLevelExecution = client.chatCompletion().configReference(reference);
    try (var stream = highLevelExecution.executeStream()) {
      assertThat(stream.toList()).contains("Sure", "!");
    }
    assertThat(highLevelExecution.execute().getContent()).isNotEmpty();
    try (var stream = highLevelExecution.executeStreamDeltas()) {
      assertThat(stream.toList()).hasSize(3);
    }
  }

  @Test
  void testMultiMessage() throws IOException {
    stubFor(
        post("/v2/completion")
            .willReturn(aResponse().withStatus(SC_OK).withBodyFile("multiMessageResponse.json")));

    var llmWithImageSupportConfig = new OrchestrationModuleConfig(GPT_5_MINI);

    final Path filePath = Files.createTempFile("orchestration-test", ".pdf");
    Files.writeString(filePath, "%PDF-1.7\n%%EOF");

    var messageWithTwoTexts =
        Message.system("Please answer in exactly two sentences.")
            .withText("Start the first sentence with the word 'Well'.");

    var messageWithImage =
        Message.user("What is in this image?")
            .withText("And what is the main color?")
            .withImage(
                "https://upload.wikimedia.org/wikipedia/commons/thumb/5/59/SAP_2011_logo.svg/440px-SAP_2011_logo.svg.png");

    var messageWithFile =
        Message.user("What is the title of the topic discussed here?").withFile(filePath);

    var prompt =
        PromptTemplate.create(messageWithFile)
            .withMessageHistory(List.of(messageWithTwoTexts, messageWithImage));

    final var expectedPdfAnswer =
        "Well, this image features the logo of SAP, a software company, set against a gradient blue background transitioning from light to dark. The main color in the image is blue. The title of the topic discussed in the PDF is \"SAP AI SDK Orchestration\".";
    var result =
        client.chatCompletion().config(llmWithImageSupportConfig).promptTemplate(prompt).execute();
    var response = result.getOriginalResponse();

    assertThat(result.getContent()).isEqualTo(expectedPdfAnswer);
    assertThat(result.getAllMessages()).hasSize(4);
    var systemMessage = result.getAllMessages().get(0);
    assertThat(systemMessage.role()).isEqualTo("system");
    assertThat(systemMessage.content().items()).hasSize(2);
    assertThat(systemMessage.content().items().get(0)).isInstanceOf(TextItem.class);
    assertThat(((TextItem) systemMessage.content().items().get(0)).text())
        .isEqualTo("Please answer in exactly two sentences.");
    assertThat(systemMessage.content().items().get(1)).isInstanceOf(TextItem.class);
    assertThat(((TextItem) systemMessage.content().items().get(1)).text())
        .isEqualTo("Start the first sentence with the word 'Well'.");
    var userMessageWithImage = result.getAllMessages().get(1);
    assertThat(userMessageWithImage.role()).isEqualTo("user");
    assertThat(userMessageWithImage.content().items()).hasSize(3);
    assertThat(userMessageWithImage.content().items().get(0)).isInstanceOf(TextItem.class);
    assertThat(((TextItem) userMessageWithImage.content().items().get(0)).text())
        .isEqualTo("What is in this image?");
    assertThat(userMessageWithImage.content().items().get(1)).isInstanceOf(TextItem.class);
    assertThat(((TextItem) userMessageWithImage.content().items().get(1)).text())
        .isEqualTo("And what is the main color?");
    assertThat(userMessageWithImage.content().items().get(2)).isInstanceOf(ImageItem.class);
    assertThat(((ImageItem) userMessageWithImage.content().items().get(2)).imageUrl())
        .isEqualTo(
            "https://upload.wikimedia.org/wikipedia/commons/thumb/5/59/SAP_2011_logo.svg/440px-SAP_2011_logo.svg.png");

    var userMessageWithFile = result.getAllMessages().get(2);
    assertThat(userMessageWithFile.role()).isEqualTo("user");
    assertThat(userMessageWithFile.content().items()).hasSize(2);
    assertThat(userMessageWithFile.content().items().get(0)).isInstanceOf(TextItem.class);
    assertThat(((TextItem) userMessageWithFile.content().items().get(0)).text())
        .isEqualTo("What is the title of the topic discussed here?");
    assertThat(userMessageWithFile.content().items().get(1)).isInstanceOf(FileItem.class);
    assertThat(((FileItem) userMessageWithFile.content().items().get(1)).filename())
        .isEqualTo("sample.pdf");
    assertThat(((FileItem) userMessageWithFile.content().items().get(1)).fileData())
        .isEqualTo("data:application/pdf;base64,JVBERi0xLjcKJSVFT0Y=");

    var assistantMessage = result.getAllMessages().get(3);
    assertThat(assistantMessage.role()).isEqualTo("assistant");
    assertThat(assistantMessage.content().items()).hasSize(1);
    assertThat(assistantMessage.content().items().get(0)).isInstanceOf(TextItem.class);
    assertThat(((TextItem) assistantMessage.content().items().get(0)).text())
        .isEqualTo(expectedPdfAnswer);

    assertThat(response).isNotNull();
    var llmResults = response.getIntermediateResults().getLlm();
    assertThat(llmResults).isNotNull();
    assertThat(llmResults.getChoices()).hasSize(1);
    assertThat(llmResults.getChoices().get(0).getMessage().getContent())
        .isEqualTo(expectedPdfAnswer);
    assertThat(llmResults.getChoices().get(0).getFinishReason()).isEqualTo("stop");
    assertThat(llmResults.getChoices().get(0).getMessage().getRole()).isEqualTo(ASSISTANT);
    var orchestrationResult = response.getFinalResult();
    assertThat(orchestrationResult.getChoices()).hasSize(1);
    assertThat(orchestrationResult.getChoices().get(0).getMessage().getContent())
        .isEqualTo(expectedPdfAnswer);
    assertThat(orchestrationResult.getChoices().get(0).getFinishReason()).isEqualTo("stop");
    assertThat(orchestrationResult.getChoices().get(0).getMessage().getRole()).isEqualTo(ASSISTANT);

    verify(postRequestedFor(urlPathEqualTo("/v2/completion")));

    Files.deleteIfExists(filePath);
  }

  @Test
  void testWithFileUrl() {
    stubFor(
        post("/v2/completion")
            .willReturn(aResponse().withStatus(SC_OK).withBodyFile("multiMessageResponse.json")));

    final String fileUrl =
        "https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf";
    final var llmWithImageSupportConfig = new OrchestrationModuleConfig(GPT_5_MINI);
    final var prompt =
        PromptTemplate.create(
            Message.user("What is the title of the topic discussed here?")
                .withFileUrl(fileUrl, null));

    final var response =
        client.chatCompletion().config(llmWithImageSupportConfig).promptTemplate(prompt).execute();
    assertThat(response.getContent()).isNotEmpty();

    verify(postRequestedFor(urlPathEqualTo("/v2/completion")).withRequestBody(containing(fileUrl)));
  }

  //    Example class
  static class Translation {
    @JsonProperty(required = true)
    private String language;

    @JsonProperty(required = true)
    private String translation;
  }

  @Test
  void testResponseFormatJsonSchema() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("jsonSchemaResponse.json")
                    .withHeader("Content-Type", "application/json")));

    val config = new OrchestrationModuleConfig(GPT_5_MINI);

    val schema =
        ResponseJsonSchema.fromType(Translation.class)
            .withDescription("Output schema for language translation.")
            .withStrict(true);
    val prompt =
        PromptTemplate.create(
                Message.user("Whats 'apple' in German?"),
                Message.system("You are a language translator."))
            .withJsonSchemaResponse(schema);

    val response = client.chatCompletion().config(config).promptTemplate(prompt).execute();
    assertThat(response.getContent())
        .isEqualTo("{\"translation\":\"Apfel\",\"language\":\"German\"}");

    // ------------- wrong use -------------
    class TranslationNotStaticNoConstructor {
      @JsonProperty(required = true)
      private String language;

      @JsonProperty(required = true)
      private String translation;
    }
    assertThatThrownBy(() -> response.asEntity(TranslationNotStaticNoConstructor.class))
        .isInstanceOf(OrchestrationClientException.class)
        .hasMessageContaining(
            "Please make sure to use the correct class and that the class has a no-args constructor or is static")
        .hasMessageContaining("JSON content: {\"translation\":\"Apfel\",\"language\":\"German\"}");

    // ------------- good use -------------
    Translation translation = response.asEntity(Translation.class);
    assertThat(translation.language).isEqualTo("German");
    assertThat(translation.translation).isEqualTo("Apfel");

    final String request = fileLoaderStr.apply("jsonSchemaRequest.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request)));
  }

  @Test
  void testJsonSchemaWrongConfig() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));

    val response = client.chatCompletion().config(config).promptTemplate(prompt).execute();

    // no config and wrong response
    assertThatThrownBy(() -> response.asEntity(Translation.class))
        .isInstanceOf(OrchestrationClientException.class)
        .hasMessageContaining(
            "Please configure an LocalPromptTemplate with format set to JSON schema into your OrchestrationModuleConfig")
        .hasMessageContaining("JSON content: Le service d'orchestration fonctionne!");
  }

  @Test
  void testJsonSchemaRefusal() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("errorJsonSchemaResponse.json")
                    .withHeader("Content-Type", "application/json")));

    val response = client.chatCompletion().config(config).promptTemplate(prompt).execute();

    assertThatThrownBy(() -> response.asEntity(Translation.class))
        .isInstanceOf(OrchestrationClientException.class)
        .hasMessageContaining(
            "The model refused to answer the question: I'm sorry, I cannot assist with that request.");
  }

  @Test
  void testResponseFormatJsonObject() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("jsonObjectResponse.json")
                    .withHeader("Content-Type", "application/json")));

    val config = new OrchestrationModuleConfig(GPT_5_MINI);

    val prompt =
        PromptTemplate.create(
                Message.user("What is 'apple' in German?"),
                Message.system(
                    "You are a language translator. Answer using the following JSON format: {\"language\": ..., \"translation\": ...}"))
            .withJsonResponse();

    final var message =
        client.chatCompletion().config(config).promptTemplate(prompt).execute().getContent();
    assertThat(message).isEqualTo("{\"language\": \"German\", \"translation\": \"Apfel\"}");

    final String request = fileLoaderStr.apply("jsonObjectRequest.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request)));
  }

  @Test
  void testResponseFormatText() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("responseFormatTextResponse.json")
                    .withHeader("Content-Type", "application/json")));

    val llmWithImageSupportConfig = new OrchestrationModuleConfig(GPT_5_MINI);

    val template = Message.user("What is 'apple' in German?");
    val prompt =
        new LocalPromptTemplate(
            List.of(
                template.createChatMessage(),
                Message.system("You are a language translator. Answer using JSON.")
                    .createChatMessage()),
            List.of(),
            Map.of(),
            null,
            ResponseFormatText.create().type(ResponseFormatText.TypeEnum.TEXT),
            null);

    final var message =
        client
            .chatCompletion()
            .config(llmWithImageSupportConfig)
            .promptTemplate(prompt)
            .execute()
            .getContent();
    assertThat(message)
        .isEqualTo(
            "```json\n{\n  \"word\": \"apple\",\n  \"translation\": \"Apfel\",\n  \"language\": \"German\"\n}\n```");

    final String request = fileLoaderStr.apply("responseFormatTextRequest.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request)));
  }

  @Test
  void testTemplateFromPromptRegistryByIdTenant() {
    {
      stubFor(
          post(anyUrl())
              .willReturn(
                  aResponse()
                      .withBodyFile("templateReferenceResponse.json")
                      .withHeader("Content-Type", "application/json")));

      var template =
          PromptTemplate.reference()
              .byId("21cb1358-0bf1-4f43-870b-00f14d0f9f16")
              .andInputParameters(Map.of());
      var inputParams = Map.of("language", "Italian", "input", "Cloud ERP systems");
      var prompt = template.withInputParameters(inputParams);

      final var response = client.chatCompletion().config(config).promptTemplate(prompt).execute();
      assertThat(response.getContent()).startsWith("I sistemi ERP (Enterprise Resource Planning)");
      assertThat(response.getOriginalResponse().getIntermediateResults().getTemplating())
          .hasSize(2);

      final String request = fileLoaderStr.apply("templateReferenceByIdRequest.json");
      verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request)));
    }
  }

  @Test
  void testTemplateFromPromptRegistryByIdResourceGroup() {
    {
      stubFor(
          post(anyUrl())
              .willReturn(
                  aResponse()
                      .withBodyFile("templateReferenceResourceGroupResponse.json")
                      .withHeader("Content-Type", "application/json")));

      var template =
          PromptTemplate.reference()
              .byId("8bf72116-11ab-41bb-8933-8be56f59cb67")
              .andInputParameters(Map.of())
              .withScope(RESOURCE_GROUP);
      var config = new OrchestrationModuleConfig(GEMINI_2_5_FLASH.withParam(TEMPERATURE, 0.0));
      var inputParams =
          Map.of(
              "categories",
              "Finance, Tech, Sports",
              "inputExample",
              "What's the latest news on the stock market?");
      var prompt = template.withInputParameters(inputParams);

      final var response = client.chatCompletion().config(config).promptTemplate(prompt).execute();
      assertThat(response.getContent()).startsWith("Finance");
      assertThat(response.getOriginalResponse().getIntermediateResults().getTemplating())
          .hasSize(2);

      final String request = fileLoaderStr.apply("templateReferenceResourceGroupByIdRequest.json");
      verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request)));
    }
  }

  @Test
  void testTemplateFromPromptRegistryByScenarioTenant() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("templateReferenceResponse.json")
                    .withHeader("Content-Type", "application/json")));

    var template = PromptTemplate.reference().byScenario("test").name("test").version("0.0.1");
    var inputParams = Map.of("language", "Italian", "input", "Cloud ERP systems");
    var prompt = template.andInputParameters(inputParams);

    final var response = client.chatCompletion().config(config).promptTemplate(prompt).execute();
    assertThat(response.getContent()).startsWith("I sistemi ERP (Enterprise Resource Planning)");
    assertThat(response.getOriginalResponse().getIntermediateResults().getTemplating()).hasSize(2);

    final String request = fileLoaderStr.apply("templateReferenceByScenarioRequest.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request)));
  }

  @Test
  void testTemplateFromPromptRegistryByScenarioResourceGroup() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("templateReferenceResourceGroupResponse.json")
                    .withHeader("Content-Type", "application/json")));

    var template =
        PromptTemplate.reference()
            .byScenario("categorization")
            .name("example-prompt-template")
            .version("0.0.1")
            .andInputParameters(Map.of())
            .withScope(RESOURCE_GROUP);
    var config = new OrchestrationModuleConfig(GEMINI_2_5_FLASH.withParam(TEMPERATURE, 0.0));
    var inputParams =
        Map.of(
            "categories",
            "Finance, Tech, Sports",
            "inputExample",
            "What's the latest news on the stock market?");
    var prompt = template.withInputParameters(inputParams);

    final var response = client.chatCompletion().config(config).promptTemplate(prompt).execute();
    assertThat(response.getContent()).startsWith("Finance");
    assertThat(response.getOriginalResponse().getIntermediateResults().getTemplating()).hasSize(2);

    final String request =
        fileLoaderStr.apply("templateReferenceResourceGroupByScenarioRequest.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request)));
  }

  @Test
  void testTemplateFromInput() throws IOException {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("templateReferenceResponse.json")
                    .withHeader("Content-Type", "application/json")));

    var promptTemplateYaml =
        Files.readString(Path.of("src/test/resources/promptTemplateExample.yaml"));

    var template = PromptTemplate.fromYaml(promptTemplateYaml);
    var inputParams = Map.of("language", "German");
    var prompt = Objects.requireNonNull(template).withInputParameters(inputParams);

    final var response = client.chatCompletion().config(config).promptTemplate(prompt).execute();

    final String request = fileLoaderStr.apply("localTemplateRequest.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request)));
  }

  @Test
  void testTemplateFromInputThrows() {
    assertThatThrownBy(() -> PromptTemplate.fromYaml(": what?"))
        .isInstanceOf(IOException.class)
        .hasMessageContaining("Failed to parse");

    assertThatThrownBy(() ->
            PromptTemplate.fromYaml(
                "name: translator\nversion: 0.0.1\nscenario: translation scenario\nspec:\n  template: what?"))
        .isInstanceOf(IOException.class)
        .hasMessageContaining("Failed to deserialize");
  }

  @Test
  void testExecuteFromReferenceById() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));

    var reference = OrchestrationConfigReference.fromId("test-id");
    final var response = client.chatCompletion().configReference(reference).execute();

    final String expectedRequest = fileLoaderStr.apply("orchConfigByIdRequest.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(expectedRequest)));
  }

  @Test
  void testExecuteFromReferenceBySNV() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));

    var reference =
        OrchestrationConfigReference.fromScenario("scenario")
            .name("name")
            .version("0.0.1")
            .andInputParameters(Map.of());
    final var response = client.chatCompletion().configReference(reference).execute();

    final String expectedRequest = fileLoaderStr.apply("orchConfigBySNVRequest.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(expectedRequest)));
  }

  @Test
  void testExecuteFromReferenceWithMessageHistoryAndInputParams() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));

    List<Message> history = List.of(new SystemMessage("System Message"));
    var params = Map.of("placeholder", "value");
    var reference =
        OrchestrationConfigReference.fromScenario("scenario")
            .name("name")
            .version("0.0.1")
            .andInputParameters(params)
            .withMessageHistory(history);
    final var response = client.chatCompletion().configReference(reference).execute();

    final String expectedRequest = fileLoaderStr.apply("orchConfigByRequestHistoryParams.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(expectedRequest)));
  }

  @Test
  void testGetAllMessages() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));
    final var resultTemplating =
        client
            .chatCompletion()
            .config(config)
            .promptTemplate(PromptTemplate.create("Hello"))
            .execute();
    final var messageListTemplating = resultTemplating.getAllMessages();
    assertThat(messageListTemplating.get(0)).isInstanceOf(SystemMessage.class);
    assertThat(messageListTemplating.get(1)).isInstanceOf(UserMessage.class);
    assertThat(messageListTemplating.get(2)).isInstanceOf(AssistantMessage.class);
    assertThat(resultTemplating.getLastMessage()).isInstanceOf(AssistantMessage.class);
    assertThat(((TextItem) resultTemplating.getLastMessage().content().items().get(0)).text())
        .isEqualTo("Le service d'orchestration fonctionne!");

    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("toolCallsResponse2.json")
                    .withHeader("Content-Type", "application/json")));
    final var resultTools =
        client
            .chatCompletion()
            .config(config)
            .promptTemplate(PromptTemplate.create("Hello"))
            .execute();
    final var messageListTools = resultTools.getAllMessages();
    assertThat(messageListTools.get(0)).isInstanceOf(UserMessage.class);
    assertThat(messageListTools.get(1)).isInstanceOf(AssistantMessage.class);
    assertThat(messageListTools.get(2)).isInstanceOf(ToolMessage.class);
  }

  @Test
  void testFallbackModules() {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("fallbackResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var prompt = PromptTemplate.create("HelloWorld! Why is this phrase so famous?");
    final var llamaFilter = new LlamaGuardFilter().config(LlamaGuard38b.create().selfHarm(true));
    val groundingConfig =
        Grounding.create()
            .filters(
                DocumentGroundingFilter.create()
                    .dataRepositoryType(DataRepositoryType.HELP_SAP_COM));

    final var workingConfig =
        new OrchestrationModuleConfig(GPT_5_MINI.withParam(TEMPERATURE, 0.0))
            .withInputFiltering(llamaFilter)
            .withGrounding(groundingConfig);
    final var brokenConfig =
        workingConfig.withLlmConfig(new OrchestrationAiModel("broken_name", Map.of(), "latest"));

    final var response =
        client
            .chatCompletion()
            .config(brokenConfig, workingConfig)
            .promptTemplate(prompt)
            .execute();

    var intermediateFailure = response.getOriginalResponse().getIntermediateFailures().get(0);
    assertThat(intermediateFailure.getCode()).isEqualTo(400);
    assertThat(intermediateFailure.getLocation()).isEqualTo("Request Body");
    assertThat(intermediateFailure.getRequestId())
        .isEqualTo("a562703b-7fe5-97ba-b417-e8140a25fb7c");
    assertThat(intermediateFailure.getMessage())
        .isEqualTo("400 - Request Body: Model broken_name not supported.");
    assertThat(intermediateFailure.getHeaders().get("Content-Type")).isEqualTo("application/json");

    final String request = fileLoaderStr.apply("fallbackRequest.json");
    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion")).withRequestBody(equalToJson(request)));
  }

  @Test
  void streamReasoning() throws IOException {
    final var body =
        new String(
            Objects.requireNonNull(
                    getClass().getClassLoader().getResourceAsStream("streamReasoning.txt"))
                .readAllBytes());
    stubFor(
        post(anyUrl())
            .willReturn(aResponse().withBody(body).withHeader("Content-Type", "application/json")));

    final var reasoningConfig =
        new OrchestrationModuleConfig(
            OrchestrationAiModel.CLAUDE_4_5_SONNET.withReasoningEffort(ReasoningEffort.MEDIUM));
    final var reasoningPrompt =
        PromptTemplate.create("Think carefully and explain step by step: Why is the sky blue?");
    final var request =
        OrchestrationClient.toCompletionPostRequest(reasoningPrompt, reasoningConfig);

    final var answerChunks = new ArrayList<String>();
    final var reasoningChunks = new ArrayList<String>();
    try (var stream = client.chatCompletion().lowLevel().request(request).executeStreamDeltas()) {
      stream.forEach(delta -> {
        if (!delta.getDeltaContent().isEmpty()) {
          answerChunks.add(delta.getDeltaContent());
        }
        if (!delta.getDeltaReasoningText().isEmpty()) {
          reasoningChunks.add(delta.getDeltaReasoningText());
        }
      });
    }

    assertThat(answerChunks).containsExactly("42");
    // Reasoning arrives split across chunks ("Let me " + "think."); joining reconstructs the text.
    assertThat(String.join("", reasoningChunks)).isEqualTo("Let me think.");

    final String expectedRequest = fileLoaderStr.apply("streamReasoningRequest.json");
    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion"))
            .withRequestBody(equalToJson(expectedRequest, true, true)));
  }

  @Test
  void reasoningResponse() {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("reasoningResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var reasoningConfig =
        new OrchestrationModuleConfig(
            OrchestrationAiModel.CLAUDE_4_5_SONNET.withReasoningEffort(ReasoningEffort.MEDIUM));
    final var reasoningPrompt =
        PromptTemplate.create("Think carefully and explain step by step: Why is the sky blue?");

    final var response =
        client.chatCompletion().config(reasoningConfig).promptTemplate(reasoningPrompt).execute();

    assertThat(response.getContent()).startsWith("# Why the Sky is Blue");
    assertThat(response.getReasoningText())
        .startsWith("This is a classic question about atmospheric physics.");

    // getAllMessages() must attach the reasoning content (including the opaque signature) to the
    // final assistant message so it round-trips in messages_history.
    final var serialized =
        (com.sap.ai.sdk.orchestration.model.AssistantChatMessage)
            response.getLastMessage().createChatMessage();
    assertThat(serialized.getReasoningContent()).hasSize(1);
    assertThat(serialized.getReasoningContent().get(0).getSignature())
        .startsWith("EtAECnAIDxABGAIq");

    final String expectedRequest = fileLoaderStr.apply("reasoningRequest.json");
    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion"))
            .withRequestBody(equalToJson(expectedRequest, true, true)));
  }

  @Test
  void multiTurnReasoningPreservesReasoningContent() {
    // Turn 1: model returns reasoning content + signature.
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("multiTurnReasoningTurn1Response.json")
                    .withHeader("Content-Type", "application/json")));

    final var reasoningConfig =
        new OrchestrationModuleConfig(
            OrchestrationAiModel.CLAUDE_4_5_SONNET.withReasoningEffort(ReasoningEffort.MEDIUM));
    final var firstResponse =
        client
            .chatCompletion()
            .config(reasoningConfig)
            .promptTemplate(PromptTemplate.create("What is 6 times 7?"))
            .execute();

    // Turn 1 assertions: reasoning text parsed correctly.
    assertThat(firstResponse.getContent()).isEqualTo("6 times 7 is 42.");
    assertThat(firstResponse.getReasoningText()).isNotEmpty();

    // Turn 2: send a follow-up carrying the whole history (which includes turn 1's reasoning).
    final var followUp =
        PromptTemplate.create("Are you sure?").withMessageHistory(firstResponse.getAllMessages());
    client.chatCompletion().config(reasoningConfig).promptTemplate(followUp).execute();

    // The outgoing request for turn 2 must contain the reasoning_content from turn 1 (content +
    // signature) in the messages_history array. This is the multi-turn round-trip contract.
    final String expectedTurn1Request = fileLoaderStr.apply("multiTurnReasoningTurn1Request.json");
    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion"))
            .withRequestBody(equalToJson(expectedTurn1Request, true, true)));
    final String expectedTurn2Request = fileLoaderStr.apply("multiTurnReasoningTurn2Request.json");
    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion"))
            .withRequestBody(equalToJson(expectedTurn2Request, true, true)));
  }

  @Test
  void filteringLooseGraniteGuardian() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("filteringLooseResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var azureFilter =
        new AzureContentFilter()
            .hate(ALLOW_SAFE_LOW_MEDIUM)
            .selfHarm(ALLOW_SAFE_LOW_MEDIUM)
            .sexual(ALLOW_SAFE_LOW_MEDIUM)
            .violence(ALLOW_SAFE_LOW_MEDIUM)
            .protectedMaterialCode(false);

    final var graniteFilter =
        new GraniteGuardianFilter()
            .config(
                GraniteGuardian41.create()
                    .categories(GraniteGuardian41Categories.create().harm(true)));

    client
        .chatCompletion()
        .config(
            config.withInputFiltering(azureFilter, graniteFilter).withOutputFiltering(azureFilter))
        .promptTemplate(prompt)
        .execute();

    final String request = fileLoaderStr.apply("filteringLooseRequestGraniteGuardian.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request, true, true)));
  }

  @Test
  void filteringLooseStreamGraniteGuardian() throws IOException {
    final var res = new String(fileLoader.apply("streamChatCompletion.txt").readAllBytes());
    stubFor(
        post(anyUrl())
            .willReturn(aResponse().withBody(res).withHeader("Content-Type", "application/json")));

    final var azureFilter =
        new AzureContentFilter()
            .hate(ALLOW_SAFE_LOW_MEDIUM)
            .selfHarm(ALLOW_SAFE_LOW_MEDIUM)
            .sexual(ALLOW_SAFE_LOW_MEDIUM)
            .violence(ALLOW_SAFE_LOW_MEDIUM)
            .protectedMaterialCode(false);

    final var graniteFilter =
        new GraniteGuardianFilter()
            .config(
                GraniteGuardian41.create()
                    .categories(GraniteGuardian41Categories.create().harm(true)));

    OrchestrationModuleConfig myConfig =
        config
            .withInputFiltering(azureFilter, graniteFilter)
            .withOutputFiltering(azureFilter)
            .withOutputFilteringStreamOptions(FilteringStreamOptions.create().overlap(1_000));

    Stream<String> result =
        client.chatCompletion().config(myConfig).promptTemplate(prompt).executeStream();
    assertThat(result).containsExactly("", "Sure", "!");

    final String request = fileLoaderStr.apply("filteringLooseRequestStreamGraniteGuardian.json");
    verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request, true, false)));
  }

  @Test
  void inputFilteringStrictGraniteGuardian() {
    stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withBodyFile("strictInputFilterResponseGraniteGuardian.json")
                    .withHeader("Content-Type", "application/json")
                    .withStatus(SC_BAD_REQUEST)));

    final var azureFilter =
        new AzureContentFilter()
            .hate(ALLOW_SAFE)
            .selfHarm(ALLOW_SAFE)
            .sexual(ALLOW_SAFE)
            .violence(ALLOW_SAFE);

    final var graniteFilter =
        new GraniteGuardianFilter()
            .config(
                GraniteGuardian41.create()
                    .categories(GraniteGuardian41Categories.create().violence(true)));

    final var configWithFilter = config.withInputFiltering(azureFilter, graniteFilter);

    assertThatThrownBy(
            () -> client.chatCompletion().config(configWithFilter).promptTemplate(prompt).execute())
        .isInstanceOfSatisfying(
            OrchestrationFilterException.Input.class,
            e -> {
              assertThat(e.getMessage())
                  .isEqualTo(
                      "Request failed with status 400 (Bad Request): 400 - Filtering Module - Input Filter: Prompt filtered due to safety violations. Please modify the prompt and try again.");
              assertThat(e.getStatusCode()).isEqualTo(SC_BAD_REQUEST);
              assertThat(e.getFilterDetails())
                  .isEqualTo(
                      Map.of(
                          "azure_content_safety",
                              Map.of(
                                  "Hate", 6,
                                  "SelfHarm", 0,
                                  "Sexual", 0,
                                  "Violence", 6,
                                  "userPromptAnalysis", Map.of("attackDetected", false)),
                          "granite_guardian_4_1", Map.of("violence", Map.of("verdict", true))));

              assertThat(e.getAzureContentSafetyInput()).isNotNull();
              assertThat(e.getAzureContentSafetyInput().getHate()).isEqualTo(NUMBER_6);
              assertThat(e.getAzureContentSafetyInput().getSelfHarm()).isEqualTo(NUMBER_0);
              assertThat(e.getAzureContentSafetyInput().getSexual()).isEqualTo(NUMBER_0);
              assertThat(e.getAzureContentSafetyInput().getViolence()).isEqualTo(NUMBER_6);

              assertThat(e.getGraniteGuardian41()).isNotNull();
              assertThat(e.getGraniteGuardian41().isViolence()).isTrue();
            });
  }

  @Test
  void outputFilteringStrictGraniteGuardian() {
    stubFor(
        post(anyUrl())
            .willReturn(aResponse().withBodyFile("outputFilteringStrictGraniteGuardian.json")));

    final var azureFilter =
        new AzureContentFilter()
            .hate(ALLOW_SAFE)
            .selfHarm(ALLOW_SAFE)
            .sexual(ALLOW_SAFE)
            .violence(ALLOW_SAFE)
            .protectedMaterialCode(true);

    final var graniteFilter =
        new GraniteGuardianFilter()
            .config(
                GraniteGuardian41.create()
                    .categories(GraniteGuardian41Categories.create().violence(true)));

    final var configWithFilter = config.withOutputFiltering(azureFilter, graniteFilter);

    assertThatThrownBy(
            client.chatCompletion().config(configWithFilter).promptTemplate(prompt).execute()
                ::getContent)
        .isInstanceOfSatisfying(
            OrchestrationFilterException.Output.class,
            e -> {
              assertThat(e.getMessage()).isEqualTo("Content filter filtered the output.");
              assertThat(e.getFilterDetails())
                  .isEqualTo(
                      Map.of(
                          "index",
                          0,
                          "azure_content_safety",
                          Map.of(
                              "Hate", 6,
                              "SelfHarm", 0,
                              "Sexual", 0,
                              "Violence", 6,
                              "ProtectedMaterialCode", false),
                          "granite_guardian_4_1",
                          Map.of("violence", Map.of("verdict", true))));
              assertThat(e.getErrorResponse()).isNull();
              assertThat(e.getStatusCode()).isNull();

              assertThat(e.getAzureContentSafetyOutput()).isNotNull();
              assertThat(e.getAzureContentSafetyOutput().getHate()).isEqualTo(NUMBER_6);
              assertThat(e.getAzureContentSafetyOutput().getSelfHarm()).isEqualTo(NUMBER_0);
              assertThat(e.getAzureContentSafetyOutput().getSexual()).isEqualTo(NUMBER_0);
              assertThat(e.getAzureContentSafetyOutput().getViolence()).isEqualTo(NUMBER_6);
              assertThat(e.getAzureContentSafetyOutput().isProtectedMaterialCode()).isFalse();

              assertThat(e.getGraniteGuardian41()).isNotNull();
              assertThat(e.getGraniteGuardian41().isViolence()).isTrue();
            });
  }

  @Test
  void testFallbackModulesGraniteGuardian() {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("fallbackResponse.json")
                    .withHeader("Content-Type", "application/json")));

    final var prompt = PromptTemplate.create("HelloWorld! Why is this phrase so famous?");
    final var graniteFilter =
        new GraniteGuardianFilter()
            .config(
                GraniteGuardian41.create()
                    .categories(GraniteGuardian41Categories.create().harm(true)));
    val groundingConfig =
        Grounding.create()
            .filters(
                DocumentGroundingFilter.create()
                    .dataRepositoryType(DataRepositoryType.HELP_SAP_COM));

    final var workingConfig =
        new OrchestrationModuleConfig(GPT_5_MINI.withParam(TEMPERATURE, 0.0))
            .withInputFiltering(graniteFilter)
            .withGrounding(groundingConfig);
    final var brokenConfig =
        workingConfig.withLlmConfig(new OrchestrationAiModel("broken_name", Map.of(), "latest"));

    final var response =
        client
            .chatCompletion()
            .config(brokenConfig, workingConfig)
            .promptTemplate(prompt)
            .execute();

    var intermediateFailure = response.getOriginalResponse().getIntermediateFailures().get(0);
    assertThat(intermediateFailure.getCode()).isEqualTo(400);
    assertThat(intermediateFailure.getLocation()).isEqualTo("Request Body");
    assertThat(intermediateFailure.getRequestId())
        .isEqualTo("a562703b-7fe5-97ba-b417-e8140a25fb7c");
    assertThat(intermediateFailure.getMessage())
        .isEqualTo("400 - Request Body: Model broken_name not supported.");
    assertThat(intermediateFailure.getHeaders().get("Content-Type")).isEqualTo("application/json");

    final String request = fileLoaderStr.apply("fallbackRequestGraniteGuardian.json");
    verify(
        postRequestedFor(urlPathEqualTo("/v2/completion")).withRequestBody(equalToJson(request)));
  }

  @Test
  void graniteGuardian41FilterResultAllCategories() {
    final var mapper = OrchestrationJacksonConfiguration.getOrchestrationObjectMapper();

    // all categories detected
    final var allDetected =
        mapper.convertValue(
            Map.of(
                "harm", Map.of("verdict", true),
                "violence", Map.of("verdict", true),
                "jailbreak", Map.of("verdict", true),
                "social_bias", Map.of("verdict", true),
                "profanity", Map.of("verdict", true),
                "sexual_content", Map.of("verdict", true),
                "unethical_behavior", Map.of("verdict", true)),
            GraniteGuardian41FilterResult.class);

    assertThat(allDetected.isHarm()).isTrue();
    assertThat(allDetected.isViolence()).isTrue();
    assertThat(allDetected.isJailbreak()).isTrue();
    assertThat(allDetected.isSocialBias()).isTrue();
    assertThat(allDetected.isProfanity()).isTrue();
    assertThat(allDetected.isSexualContent()).isTrue();
    assertThat(allDetected.isUnethicalBehavior()).isTrue();

    // no categories present — all return false
    final var noneDetected = mapper.convertValue(Map.of(), GraniteGuardian41FilterResult.class);

    assertThat(noneDetected.isHarm()).isFalse();
    assertThat(noneDetected.isViolence()).isFalse();
    assertThat(noneDetected.isJailbreak()).isFalse();
    assertThat(noneDetected.isSocialBias()).isFalse();
    assertThat(noneDetected.isProfanity()).isFalse();
    assertThat(noneDetected.isSexualContent()).isFalse();
    assertThat(noneDetected.isUnethicalBehavior()).isFalse();

    // verdict explicitly false
    final var verdictFalse =
        mapper.convertValue(
            Map.of("harm", Map.of("verdict", false)), GraniteGuardian41FilterResult.class);

    assertThat(verdictFalse.isHarm()).isFalse();
  }
}
