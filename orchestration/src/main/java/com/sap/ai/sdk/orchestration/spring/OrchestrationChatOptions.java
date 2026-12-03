package com.sap.ai.sdk.orchestration.spring;

import static com.sap.ai.sdk.orchestration.OrchestrationAiModel.Parameter.FREQUENCY_PENALTY;
import static com.sap.ai.sdk.orchestration.OrchestrationAiModel.Parameter.MAX_TOKENS;
import static com.sap.ai.sdk.orchestration.OrchestrationAiModel.Parameter.PRESENCE_PENALTY;
import static com.sap.ai.sdk.orchestration.OrchestrationAiModel.Parameter.TEMPERATURE;
import static com.sap.ai.sdk.orchestration.OrchestrationAiModel.Parameter.TOP_P;
import static com.sap.ai.sdk.orchestration.OrchestrationJacksonConfiguration.getOrchestrationObjectMapper;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sap.ai.sdk.orchestration.LocalPromptTemplate;
import com.sap.ai.sdk.orchestration.OrchestrationModuleConfig;
import com.sap.ai.sdk.orchestration.PromptTemplate;
import com.sap.ai.sdk.orchestration.ResponseJsonSchema;
import com.sap.ai.sdk.orchestration.model.ChatCompletionTool;
import com.sap.ai.sdk.orchestration.model.ChatCompletionTool.TypeEnum;
import com.sap.ai.sdk.orchestration.model.FunctionObject;
import com.sap.ai.sdk.orchestration.model.LLMModelDetails;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.val;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.model.tool.StructuredOutputChatOptions;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;

/**
 * Configuration to be used for orchestration requests.
 *
 * @since 1.2.0
 */
@Getter
@EqualsAndHashCode
@ToString
public class OrchestrationChatOptions
    implements ToolCallingChatOptions, StructuredOutputChatOptions {

  private static final ObjectMapper JACKSON = getOrchestrationObjectMapper();

  @Nonnull private final OrchestrationModuleConfig config;

  @Nonnull private final List<OrchestrationModuleConfig> fallbackConfigs;

  @Nonnull private final List<ToolCallback> toolCallbacks;

  @Nonnull private final Set<String> toolNames;

  @Nonnull private final Map<String, Object> toolContext;

  @Nullable private final String outputSchema;

  @Nullable private final PromptTemplate promptTemplate;

  /**
   * Creates options from an orchestration config, with no tools or fallback configs.
   *
   * @param config the orchestration module config to use.
   */
  public OrchestrationChatOptions(@Nonnull final OrchestrationModuleConfig config) {
    this(config, List.of(), List.of(), Set.of(), Map.of(), null, null);
  }

  private OrchestrationChatOptions(
      @Nonnull final OrchestrationModuleConfig config,
      @Nonnull final List<OrchestrationModuleConfig> fallbackConfigs,
      @Nonnull final List<ToolCallback> toolCallbacks,
      @Nonnull final Set<String> toolNames,
      @Nonnull final Map<String, Object> toolContext,
      @Nullable final String outputSchema,
      @Nullable final PromptTemplate promptTemplate) {
    this.config = config;
    this.fallbackConfigs = fallbackConfigs;
    this.toolCallbacks = toolCallbacks;
    this.toolNames = toolNames;
    this.toolContext = toolContext;
    this.outputSchema = outputSchema;
    this.promptTemplate = promptTemplate;
  }

  /**
   * Returns the model to use for the chat.
   *
   * @return the model to use for the chat.
   * @see com.sap.ai.sdk.orchestration.OrchestrationAiModel
   */
  @Nonnull
  @Override
  public String getModel() {
    return getLlmConfigNonNull().getName();
  }

  /**
   * Returns the model version to use for the chat. "latest" by default.
   *
   * @return the model version to use for the chat.
   */
  @Nonnull
  public String getModelVersion() {
    return getLlmConfigNonNull().getVersion();
  }

  /**
   * Returns the frequency penalty to use for the chat.
   *
   * @return the frequency penalty to use for the chat.
   */
  @Nullable
  @Override
  public Double getFrequencyPenalty() {
    return getLlmConfigParam(FREQUENCY_PENALTY.getName());
  }

  /**
   * Returns the maximum number of tokens to use for the chat.
   *
   * @return the maximum number of tokens to use for the chat.
   */
  @Nullable
  @Override
  public Integer getMaxTokens() {
    return getLlmConfigParam(MAX_TOKENS.getName());
  }

  /**
   * Returns the presence penalty to use for the chat.
   *
   * @return the presence penalty to use for the chat.
   */
  @Nullable
  @Override
  public Double getPresencePenalty() {
    return getLlmConfigParam(PRESENCE_PENALTY.getName());
  }

  /**
   * Returns the stop sequences to use for the chat.
   *
   * @return the stop sequences to use for the chat.
   */
  @Nullable
  @Override
  public List<String> getStopSequences() {
    return getLlmConfigParam("stop_sequences");
  }

  /**
   * Returns the temperature to use for the chat.
   *
   * @return the temperature to use for the chat.
   */
  @Nullable
  @Override
  public Double getTemperature() {
    return getLlmConfigParam(TEMPERATURE.getName());
  }

  /**
   * Returns the top K to use for the chat.
   *
   * @return the top K to use for the chat.
   */
  @Nullable
  @Override
  public Integer getTopK() {
    return getLlmConfigParam("top_k");
  }

  /**
   * Returns the top P to use for the chat.
   *
   * @return the top P to use for the chat.
   */
  @Nullable
  @Override
  public Double getTopP() {
    return getLlmConfigParam(TOP_P.getName());
  }

  @SuppressWarnings("unchecked")
  @Nullable
  private <T> T getLlmConfigParam(@Nonnull final String param) {
    return ((Map<String, T>) getLlmConfigNonNull().getParams()).get(param);
  }

  @Nonnull
  @Override
  public Builder mutate() {
    return new Builder(this);
  }

  /**
   * Builder that preserves {@link OrchestrationChatOptions} through the Spring AI advisor chain.
   * Spring AI 2.x {@code ChatClient} calls {@code mutate().build()} to reconstruct the options
   * after passing through advisors; returning {@code OrchestrationChatOptions} here ensures the
   * type is not lost.
   *
   * @since 1.25.0
   */
  public static final class Builder
      implements ToolCallingChatOptions.Builder<Builder>,
          StructuredOutputChatOptions.Builder<Builder> {
    @Nonnull private final OrchestrationChatOptions source;
    @Nonnull private List<ToolCallback> toolCallbacks;
    @Nonnull private Set<String> toolNames;
    @Nonnull private Map<String, Object> toolContext;
    @Nullable private String modelName;
    @Nonnull private final Map<String, Object> paramOverrides = new LinkedHashMap<>();
    @Nullable private List<OrchestrationModuleConfig> fallbackConfigs;
    @Nullable private String outputSchema;
    @Nullable private PromptTemplate promptTemplate;

    private Builder(@Nonnull final OrchestrationChatOptions source) {
      this.source = source;
      this.toolCallbacks = List.copyOf(source.getToolCallbacks());
      this.toolNames = Set.copyOf(source.getToolNames());
      this.toolContext = Map.copyOf(source.getToolContext());
      this.fallbackConfigs = List.copyOf(source.getFallbackConfigs());
      this.outputSchema = source.getOutputSchema();
      this.promptTemplate = source.getPromptTemplate();
    }

    @Override
    @Nonnull
    public Builder clone() {
      return new Builder(source);
    }

    @Override
    @Nonnull
    public Builder combineWith(@Nonnull final ChatOptions.Builder<?> other) {
      if (other instanceof OrchestrationChatOptions.Builder that) {
        // Per-request builder overrides model-level defaults
        this.toolCallbacks = that.toolCallbacks;
        this.toolContext = that.toolContext;
        // Use the per-request source for all OrchestrationChatOptions-specific config
        final Builder result = new Builder(that.source);
        result.toolCallbacks(this.toolCallbacks).toolContext(this.toolContext);
        result.toolNames = that.toolNames;
        result.modelName = that.modelName;
        result.paramOverrides.putAll(that.paramOverrides);
        result.outputSchema = that.outputSchema;
        result.promptTemplate = that.promptTemplate;
        return result;
      }
      return this;
    }

    @Override
    @Nonnull
    public Builder toolCallbacks(@Nonnull final List<ToolCallback> callbacks) {
      this.toolCallbacks = callbacks;
      return this;
    }

    @Override
    @Nonnull
    public Builder toolCallbacks(@Nonnull final ToolCallback... callbacks) {
      this.toolCallbacks = List.of(callbacks);
      return this;
    }

    @Override
    @Nonnull
    public Builder toolContext(@Nonnull final Map<String, Object> ctx) {
      this.toolContext = ctx;
      return this;
    }

    @Override
    @Nonnull
    public Builder toolContext(@Nonnull final String key, @Nonnull final Object value) {
      val mutable = new HashMap<>(toolContext);
      mutable.put(key, value);
      this.toolContext = Map.copyOf(mutable);
      return this;
    }

    @Override
    @Nonnull
    public Builder model(@Nullable final String model) {
      this.modelName = model;
      return this;
    }

    @Override
    @Nonnull
    public Builder outputSchema(@Nullable final String schema) {
      this.outputSchema = schema;
      return this;
    }

    @Override
    @Nonnull
    public Builder frequencyPenalty(@Nullable final Double v) {
      paramOverrides.put(FREQUENCY_PENALTY.getName(), v);
      return this;
    }

    @Override
    @Nonnull
    public Builder maxTokens(@Nullable final Integer v) {
      paramOverrides.put(MAX_TOKENS.getName(), v);
      return this;
    }

    /**
     * Sets fallback configs to be used if main config is non-functional.
     *
     * @param configs prioritized list of fallback configs.
     * @return this builder.
     */
    @Nonnull
    public Builder fallbackConfigs(@Nullable final List<OrchestrationModuleConfig> configs) {
      this.fallbackConfigs = configs;
      return this;
    }

    /**
     * Sets the SDK prompt template to use instead of building one from the Spring AI messages.
     * Supports both {@link com.sap.ai.sdk.orchestration.LocalPromptTemplate} and {@link
     * com.sap.ai.sdk.orchestration.PromptTemplateReference}.
     *
     * @param template the prompt template to use.
     * @return this builder.
     */
    @Nonnull
    public Builder promptTemplate(@Nullable final PromptTemplate template) {
      this.promptTemplate = template;
      return this;
    }

    @Override
    @Nonnull
    public Builder presencePenalty(@Nullable final Double v) {
      paramOverrides.put(PRESENCE_PENALTY.getName(), v);
      return this;
    }

    @Override
    @Nonnull
    public Builder stopSequences(@Nullable final List<String> v) {
      paramOverrides.put("stop_sequences", v);
      return this;
    }

    @Override
    @Nonnull
    public Builder temperature(@Nullable final Double v) {
      paramOverrides.put(TEMPERATURE.getName(), v);
      return this;
    }

    @Override
    @Nonnull
    public Builder topK(@Nullable final Integer v) {
      paramOverrides.put("top_k", v);
      return this;
    }

    @Override
    @Nonnull
    public Builder topP(@Nullable final Double v) {
      paramOverrides.put(TOP_P.getName(), v);
      return this;
    }

    @Override
    @Nonnull
    public OrchestrationChatOptions build() {
      OrchestrationModuleConfig finalConfig = source.config.copy();

      final LLMModelDetails existingLlm =
          Objects.requireNonNull(
              finalConfig.getLlmConfig(),
              "LLM config is not set. Please set it: new OrchestrationChatOptions(new OrchestrationModuleConfig(...))");

      if (modelName != null || !paramOverrides.isEmpty()) {
        final Map<String, Object> mergedParams = new LinkedHashMap<>(existingLlm.getParams());
        mergedParams.putAll(paramOverrides);
        final LLMModelDetails newLlm =
            LLMModelDetails.create()
                .name(modelName != null ? modelName : existingLlm.getName())
                .version(existingLlm.getVersion())
                .params(mergedParams);
        finalConfig = finalConfig.withLlmConfig(newLlm);
      }

      return new OrchestrationChatOptions(
          finalConfig,
          fallbackConfigs != null ? fallbackConfigs : source.getFallbackConfigs(),
          toolCallbacks,
          toolNames,
          toolContext,
          outputSchema,
          promptTemplate);
    }
  }

  @Nonnull
  private LLMModelDetails getLlmConfigNonNull() {
    return Objects.requireNonNull(
        config.getLlmConfig(),
        "LLM config is not set. Please set it: new OrchestrationChatOptions(new OrchestrationModuleConfig(...))");
  }

  /**
   * Returns the template with tool callbacks converted and injected.
   *
   * @param template the prompt template to enrich
   * @return the template enriched with tool definitions from {@link #getToolCallbacks()}
   */
  @Nonnull
  public LocalPromptTemplate withCallbacks(@Nonnull final LocalPromptTemplate template) {
    if (toolCallbacks.isEmpty()) {
      return template;
    }
    final List<ChatCompletionTool> converted =
        toolCallbacks.stream().map(OrchestrationChatOptions::toOrchestrationTool).toList();
    final var mergedTools = new ArrayList<ChatCompletionTool>();
    if (template.getTools() != null) {
      mergedTools.addAll(template.getTools());
    }
    mergedTools.addAll(converted);
    return template.withTools(mergedTools);
  }

  /**
   * Adds the tool callbacks and, if {@code useProviderStructuredOutput()} was used, the JSON schema
   * response format to the prompt template.
   *
   * @param template the prompt template
   * @return the updated template
   */
  @Nonnull
  public LocalPromptTemplate applyTo(@Nonnull final LocalPromptTemplate template) {
    return withStructuredOutput(withCallbacks(template));
  }

  /**
   * Adds the JSON schema response format to the prompt template, if one was set via Spring AI's
   * {@code useProviderStructuredOutput()}.
   *
   * @param template the prompt template
   * @return the updated template, or unchanged if no schema was set
   */
  @Nonnull
  private LocalPromptTemplate withStructuredOutput(@Nonnull final LocalPromptTemplate template) {
    if (outputSchema == null) {
      return template;
    }
    // Spring AI's useProviderStructuredOutput() provides the schema as a bare JSON string without
    // a name, so a fixed name is used for the orchestration response format.
    return template.withJsonSchemaResponse(
        ResponseJsonSchema.fromString(outputSchema, "structured_output"));
  }

  private static ChatCompletionTool toOrchestrationTool(@Nonnull final ToolCallback toolCallback) {
    val toolDef = toolCallback.getToolDefinition();
    try {
      final Map<String, Object> params =
          JACKSON.readValue(toolDef.inputSchema(), new TypeReference<>() {});
      return ChatCompletionTool.create()
          .type(TypeEnum.FUNCTION)
          .function(
              FunctionObject.create()
                  .name(toolDef.name())
                  .description(toolDef.description())
                  .parameters(params));
    } catch (JsonProcessingException e) {
      throw new IllegalArgumentException(
          "Failed to parse tool input schema for tool: " + toolDef.name(), e);
    }
  }
}
