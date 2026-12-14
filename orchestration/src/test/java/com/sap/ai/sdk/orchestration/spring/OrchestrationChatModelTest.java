package com.sap.ai.sdk.orchestration.spring;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.exactly;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED;
import static com.sap.ai.sdk.orchestration.OrchestrationAiModel.GPT_4O;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.sap.ai.sdk.orchestration.Message;
import com.sap.ai.sdk.orchestration.OrchestrationAiModel;
import com.sap.ai.sdk.orchestration.OrchestrationClient;
import com.sap.ai.sdk.orchestration.OrchestrationModuleConfig;
import com.sap.ai.sdk.orchestration.PromptTemplate;
import com.sap.ai.sdk.orchestration.ResponseJsonSchema;
import com.sap.cloud.sdk.cloudplatform.connectivity.ApacheHttpClient5Accessor;
import com.sap.cloud.sdk.cloudplatform.connectivity.ApacheHttpClient5Cache;
import com.sap.cloud.sdk.cloudplatform.connectivity.DefaultHttpDestination;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import lombok.val;
import org.apache.hc.client5.http.classic.HttpClient;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.InputStreamEntity;
import org.apache.hc.core5.http.message.BasicClassicHttpResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.support.ToolCallbacks;
import reactor.core.publisher.Flux;

@WireMockTest
class OrchestrationChatModelTest {

  private final Function<String, InputStream> fileLoader =
      filename -> Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream(filename));

  private static OrchestrationChatModel client;
  private static OrchestrationChatOptions defaultOptions;
  private static Prompt prompt;

  @BeforeEach
  void setup(WireMockRuntimeInfo server) {
    final DefaultHttpDestination destination =
        DefaultHttpDestination.builder(server.getHttpBaseUrl()).build();
    client = new OrchestrationChatModel(new OrchestrationClient(destination));
    defaultOptions = new OrchestrationChatOptions(new OrchestrationModuleConfig(GPT_4O));
    client.setDefaultOptions(defaultOptions);
    prompt = new Prompt("Hello World! Why is this phrase so famous?", defaultOptions);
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
    val result = client.call(prompt);

    assertThat(result).isNotNull();
    assertThat(result.getResult().getOutput().getText()).isNotEmpty();
  }

  @Test
  void testThrowsOnMissingChatOptions() {
    assertThatThrownBy(() -> client.call(new Prompt("test")))
        .isExactlyInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Please add OrchestrationChatOptions to the Prompt");
    assertThatThrownBy(() -> client.stream(new Prompt("test")))
        .isExactlyInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Please add OrchestrationChatOptions to the Prompt");
  }

  @Test
  void testStreamCompletion() throws IOException {
    try (val inputStream = spy(fileLoader.apply("streamChatCompletion.txt"))) {

      val httpClient = mock(HttpClient.class);
      ApacheHttpClient5Accessor.setHttpClientFactory(destination -> httpClient);

      // Create a mock response
      val mockResponse = new BasicClassicHttpResponse(200, "OK");
      val inputStreamEntity = new InputStreamEntity(inputStream, ContentType.TEXT_PLAIN);
      mockResponse.setEntity(inputStreamEntity);
      mockResponse.setHeader("Content-Type", "text/event-flux");

      // Configure the HttpClient mock to return the mock response
      doReturn(mockResponse).when(httpClient).executeOpen(any(), any(), any());

      Flux<ChatResponse> flux = client.stream(prompt);
      val deltaList = flux.toStream().toList();

      assertThat(deltaList).hasSize(3);
      // the first delta doesn't have any content
      assertThat(deltaList.get(0).getResult().getOutput().getText()).isEqualTo("");
      assertThat(deltaList.get(1).getResult().getOutput().getText()).isEqualTo("Sure");
      assertThat(deltaList.get(2).getResult().getOutput().getText()).isEqualTo("!");

      assertThat(deltaList.get(0).getResult().getMetadata().getFinishReason()).isEqualTo("");
      assertThat(deltaList.get(1).getResult().getMetadata().getFinishReason()).isEqualTo("");
      assertThat(deltaList.get(2).getResult().getMetadata().getFinishReason()).isEqualTo("stop");

      Mockito.verify(inputStream, times(1)).close();
    }
  }

  @Test
  void testStreamCancellationClosesResponse() throws IOException {
    try (var inputStream = spy(fileLoader.apply("streamChatCompletion.txt"))) {
      var httpClient = mock(HttpClient.class);
      ApacheHttpClient5Accessor.setHttpClientFactory(destination -> httpClient);
      var response = new BasicClassicHttpResponse(200, "OK");
      response.setEntity(new InputStreamEntity(inputStream, ContentType.TEXT_PLAIN));
      response.setHeader("Content-Type", "text/event-stream");
      doReturn(response).when(httpClient).executeOpen(any(), any(), any());

      assertThat(client.stream(prompt).take(1).collectList().block()).hasSize(1);
      Mockito.verify(inputStream, times(1)).close();
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"streamError.txt", "streamChatCompletionOutputFilter.txt"})
  void testStreamErrorsAndFilteringCloseResponse(String fixture) throws IOException {
    try (var inputStream = spy(fileLoader.apply(fixture))) {
      var httpClient = mock(HttpClient.class);
      ApacheHttpClient5Accessor.setHttpClientFactory(destination -> httpClient);
      var response = new BasicClassicHttpResponse(200, "OK");
      response.setEntity(new InputStreamEntity(inputStream, ContentType.TEXT_PLAIN));
      response.setHeader("Content-Type", "text/event-stream");
      doReturn(response).when(httpClient).executeOpen(any(), any(), any());

      if (fixture.equals("streamError.txt")) {
        assertThatThrownBy(() -> client.stream(prompt).collectList().block())
            .isInstanceOf(com.sap.ai.sdk.orchestration.OrchestrationClientException.class);
      } else {
        assertThat(client.stream(prompt).collectList().block())
            .anySatisfy(delta ->
                assertThat(delta.getResult().getMetadata().getFinishReason())
                    .isEqualTo("content_filter"));
      }
      Mockito.verify(inputStream, times(1)).close();
    }
  }

  @Test
  void testToolCallsExecution() throws IOException {
    // https://platform.openai.com/docs/guides/function-calling
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .inScenario("Tool Calls")
            .whenScenarioStateIs(STARTED)
            .willReturn(
                aResponse()
                    .withBodyFile("toolCallsResponse.json")
                    .withHeader("Content-Type", "application/json"))
            .willSetStateTo("Second Call"));

    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .inScenario("Tool Calls")
            .whenScenarioStateIs("Second Call")
            .willReturn(
                aResponse()
                    .withBodyFile("toolCallsResponse2.json")
                    .withHeader("Content-Type", "application/json")));
    val options =
        defaultOptions.mutate().toolCallbacks(ToolCallbacks.from(new WeatherMethod())).build();
    val prompt = new Prompt("What is the weather in Potsdam and in Toulouse?", options);
    val result =
        Objects.requireNonNull(
            ChatClient.builder(client).build().prompt(prompt).call().chatResponse(),
            "Chat response is null");

    assertThat(result.getResult().getOutput().getText())
        .isEqualTo("The current temperature in Potsdam is 30°C and in Toulouse 30°C.");

    try (var request1InputStream = fileLoader.apply("toolCallsRequest.json")) {
      try (var request2InputStream = fileLoader.apply("toolCallsRequest2.json")) {
        final String request1 = new String(request1InputStream.readAllBytes());
        final String request2 = new String(request2InputStream.readAllBytes());
        verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request1)));
        verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request2)));
      }
    }
  }

  @Test
  void testUseProviderStructuredOutputPopulatesSchema() throws IOException {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("jsonSchemaResponse.json")
                    .withHeader("Content-Type", "application/json")));

    val translation =
        ChatClient.builder(client)
            .build()
            .prompt(new Prompt("Whats 'apple' in German?", defaultOptions))
            .call()
            .entity(Translation.class, spec -> spec.useProviderStructuredOutput());

    assertThat(translation).isNotNull();
    assertThat(translation.translation()).isEqualTo("Apfel");
    assertThat(translation.language()).isEqualTo("German");

    // useProviderStructuredOutput() must send the schema as a native json_schema response format.
    try (var requestInputStream = fileLoader.apply("springResponseFormatRequest.json")) {
      final String request = new String(requestInputStream.readAllBytes());
      verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request)));
    }
  }

  @Test
  void testStructuredOutputValidationRetries() {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .inScenario("Schema Validation Retry")
            .whenScenarioStateIs(STARTED)
            .willReturn(
                aResponse()
                    .withBodyFile("responseFormatTextResponse.json")
                    .withHeader("Content-Type", "application/json"))
            .willSetStateTo("Second Call"));

    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .inScenario("Schema Validation Retry")
            .whenScenarioStateIs("Second Call")
            .willReturn(
                aResponse()
                    .withBodyFile("jsonSchemaResponse.json")
                    .withHeader("Content-Type", "application/json")));

    val translation =
        ChatClient.builder(client)
            .build()
            .prompt(new Prompt("Whats 'apple' in German?", defaultOptions))
            .call()
            .entity(Translation.class, spec -> spec.validateSchema());

    assertThat(translation).isNotNull();
    assertThat(translation.translation()).isEqualTo("Apfel");
    assertThat(translation.language()).isEqualTo("German");
    // First response failed validation, so validateSchema re-prompted: exactly two completion
    // calls.
    verify(exactly(2), postRequestedFor(urlPathEqualTo("/v2/completion")));
  }

  /** Target type for structured output tests. */
  public record Translation(String translation, String language) {}

  @Test
  void testChatMemory() throws IOException {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .inScenario("Chat Memory")
            .whenScenarioStateIs(STARTED)
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json") // The response is not important
                    .withHeader("Content-Type", "application/json"))
            .willSetStateTo("Second Call"));

    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .inScenario("Chat Memory")
            .whenScenarioStateIs("Second Call")
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json") // The response is not important
                    .withHeader("Content-Type", "application/json")));

    val repository = new InMemoryChatMemoryRepository();
    val memory = MessageWindowChatMemory.builder().chatMemoryRepository(repository).build();
    val advisor = MessageChatMemoryAdvisor.builder(memory).build();
    val cl =
        ChatClient.builder(client)
            .defaultAdvisors(advisor)
            .defaultOptions(defaultOptions.mutate())
            .build();
    val prompt1 = new Prompt("What is the capital of France?");
    val prompt2 = new Prompt("And what is the typical food there?");

    cl.prompt(prompt1)
        .advisors(spec -> spec.param(ChatMemory.CONVERSATION_ID, "test-conversation"))
        .call()
        .content();
    cl.prompt(prompt2)
        .advisors(spec -> spec.param(ChatMemory.CONVERSATION_ID, "test-conversation"))
        .call()
        .content();
    // The response is not important
    // We just want to verify that the second call remembered the first call
    try (var requestInputStream = fileLoader.apply("chatMemory.json")) {
      final String request = new String(requestInputStream.readAllBytes());
      verify(postRequestedFor(anyUrl()).withRequestBody(equalToJson(request)));
    }
  }

  @Test
  void testLocalPromptTemplateInOptions() {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("templatingResponse.json")
                    .withHeader("Content-Type", "application/json")));

    var schema = ResponseJsonSchema.fromType(Translation.class);
    var sdkTemplate =
        PromptTemplate.create(
                Message.system("You are a multi language translator"),
                Message.user("Translate '{{ ?phrase }}' into {{ ?language }}"))
            .withInputParameters(
                Map.of("phrase", "Orchestration Service is working!", "language", "French"))
            .withJsonSchemaResponse(schema);

    var options = defaultOptions.mutate().promptTemplate(sdkTemplate).build();
    var result = client.call(new Prompt("ignored by template", options));

    assertThat(result).isNotNull();
    assertThat(result.getResult().getOutput().getText())
        .isEqualTo("Le service d'orchestration fonctionne!");
  }

  @Test
  void testPromptTemplateReferenceInOptions() {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("templateReferenceResponse.json")
                    .withHeader("Content-Type", "application/json")));

    var ref =
        PromptTemplate.reference()
            .byScenario("test")
            .name("test")
            .version("0.0.1")
            .andInputParameters(
                Map.of(
                    "language",
                    "Italian",
                    "input",
                    "Give me a short introduction of Cloud ERP systems."));

    var options = defaultOptions.mutate().promptTemplate(ref).build();
    var result = client.call(new Prompt("ignored by reference", options));

    assertThat(result).isNotNull();
    assertThat(result.getResult().getOutput().getText())
        .isEqualTo(
            "I sistemi ERP (Enterprise Resource Planning) basati su cloud sono soluzioni software che consentono alle aziende di gestire e integrare le loro operazioni aziendali principali attraverso una piattaforma centralizzata accessibile via internet. A differenza dei");
  }

  @Test
  void testFallbackModules() throws IOException {
    stubFor(
        post(urlPathEqualTo("/v2/completion"))
            .willReturn(
                aResponse()
                    .withBodyFile("fallbackResponse.json")
                    .withHeader("Content-Type", "application/json")));

    val brokenConfig =
        new OrchestrationModuleConfig(new OrchestrationAiModel("broken_name", Map.of(), "latest"));

    val workingConfig = new OrchestrationModuleConfig(GPT_4O);

    val options =
        new OrchestrationChatOptions(brokenConfig)
            .mutate()
            .fallbackConfigs(List.of(workingConfig))
            .build();

    val result = client.call(new Prompt("Hello World! Why is this phrase so famous?", options));

    assertThat(result).isNotNull();
    assertThat(result.getResult().getOutput().getText()).isNotEmpty();
    assertThat(result).isInstanceOf(OrchestrationSpringChatResponse.class);

    val intermediateFailures =
        ((OrchestrationSpringChatResponse) result)
            .getOrchestrationResponse()
            .getOriginalResponse()
            .getIntermediateFailures();
    assertThat(intermediateFailures).hasSize(1);
    assertThat(intermediateFailures.get(0).getCode()).isEqualTo(400);
    assertThat(intermediateFailures.get(0).getMessage()).contains("broken_name");

    try (var requestInputStream = fileLoader.apply("springFallbackRequest.json")) {
      final String request = new String(requestInputStream.readAllBytes());
      verify(
          postRequestedFor(urlPathEqualTo("/v2/completion")).withRequestBody(equalToJson(request)));
    }
  }

  @Test
  void testStreamFallbackModules() throws IOException {
    try (val inputStream = spy(fileLoader.apply("streamFallbackChatCompletion.txt"))) {

      val httpClient = mock(HttpClient.class);
      ApacheHttpClient5Accessor.setHttpClientFactory(destination -> httpClient);

      val mockResponse = new BasicClassicHttpResponse(200, "OK");
      mockResponse.setEntity(new InputStreamEntity(inputStream, ContentType.TEXT_PLAIN));
      mockResponse.setHeader("Content-Type", "text/event-flux");

      val requestCaptor = ArgumentCaptor.forClass(ClassicHttpRequest.class);
      doReturn(mockResponse).when(httpClient).executeOpen(any(), requestCaptor.capture(), any());

      val brokenConfig =
          new OrchestrationModuleConfig(
              new OrchestrationAiModel("broken_name", Map.of(), "latest"));
      val workingConfig = new OrchestrationModuleConfig(GPT_4O);

      val options =
          new OrchestrationChatOptions(brokenConfig)
              .mutate()
              .fallbackConfigs(List.of(workingConfig))
              .build();

      Flux<ChatResponse> flux =
          client.stream(new Prompt("Hello World! Why is this phrase so famous?", options));
      val deltaList = flux.toStream().toList();

      assertThat(deltaList).hasSize(3);
      assertThat(deltaList.get(0).getResult().getOutput().getText()).isEqualTo("");
      assertThat(deltaList.get(1).getResult().getOutput().getText()).isEqualTo("Sure");
      assertThat(deltaList.get(2).getResult().getOutput().getText()).isEqualTo("!");
      assertThat(deltaList.get(2).getResult().getMetadata().getFinishReason()).isEqualTo("stop");

      try (var requestInputStream = fileLoader.apply("springFallbackStreamRequest.json")) {
        final String expectedBody = new String(requestInputStream.readAllBytes());
        final String actualBody =
            new String(requestCaptor.getValue().getEntity().getContent().readAllBytes());
        assertThat(actualBody).isEqualToIgnoringWhitespace(expectedBody);
      }

      Mockito.verify(inputStream, times(1)).close();
    }
  }
}
