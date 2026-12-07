package com.sap.ai.sdk.orchestration.spring;

import static com.sap.ai.sdk.orchestration.OrchestrationAiModel.GPT_4O;
import static com.sap.ai.sdk.orchestration.model.MessageToolCall.TypeEnum.FUNCTION;

import com.sap.ai.sdk.orchestration.AssistantMessage;
import com.sap.ai.sdk.orchestration.LocalPromptTemplate;
import com.sap.ai.sdk.orchestration.OrchestrationChatCompletionDelta;
import com.sap.ai.sdk.orchestration.OrchestrationClient;
import com.sap.ai.sdk.orchestration.OrchestrationModuleConfig;
import com.sap.ai.sdk.orchestration.PromptTemplate;
import com.sap.ai.sdk.orchestration.PromptTemplateReference;
import com.sap.ai.sdk.orchestration.SystemMessage;
import com.sap.ai.sdk.orchestration.ToolMessage;
import com.sap.ai.sdk.orchestration.UserMessage;
import com.sap.ai.sdk.orchestration.model.MessageToolCall;
import com.sap.ai.sdk.orchestration.model.MessageToolCallFunction;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

/**
 * Spring AI integration for the orchestration service.
 *
 * @since 1.2.0
 */
@Slf4j
public class OrchestrationChatModel implements ChatModel {
  @Nonnull private final OrchestrationClient client;

  @Setter @Nullable private OrchestrationChatOptions defaultOptions;

  /**
   * Default constructor.
   *
   * @since 1.2.0
   */
  public OrchestrationChatModel() {
    this(new OrchestrationClient());
  }

  /**
   * Constructor with a custom client.
   *
   * @param client the custom client to use.
   * @since 1.2.0
   */
  public OrchestrationChatModel(@Nonnull final OrchestrationClient client) {
    this.client = client;
  }

  @Nonnull
  @Override
  public ChatOptions getOptions() {
    if (defaultOptions != null) {
      return defaultOptions;
    }
    return new OrchestrationChatOptions(new OrchestrationModuleConfig(GPT_4O));
  }

  @Nonnull
  @Override
  public ChatResponse call(@Nonnull final Prompt prompt) {
    if (prompt.getOptions() instanceof OrchestrationChatOptions options) {

      val orchestrationPrompt = resolveTemplate(prompt, options);

      return new OrchestrationSpringChatResponse(
          client
              .chatCompletion()
              .config(
                  options.getConfig(),
                  options.getFallbackConfigs().toArray(OrchestrationModuleConfig[]::new))
              .promptTemplate(orchestrationPrompt)
              .execute());
    }
    throw new IllegalArgumentException(
        "Please add OrchestrationChatOptions to the Prompt: new Prompt(\"message\", new OrchestrationChatOptions(config))");
  }

  @Override
  @Nonnull
  public Flux<ChatResponse> stream(@Nonnull final Prompt prompt) {

    if (prompt.getOptions() instanceof OrchestrationChatOptions options) {

      val orchestrationPrompt = resolveTemplate(prompt, options);
      final Flux<OrchestrationChatCompletionDelta> flux =
          Flux.fromStream(() ->
              client
                  .chatCompletion()
                  .config(
                      options.getConfig(),
                      options.getFallbackConfigs().toArray(OrchestrationModuleConfig[]::new))
                  .promptTemplate(orchestrationPrompt)
                  .executeStreamDeltas());
      return flux.map(OrchestrationSpringChatDelta::new);
    }
    throw new IllegalArgumentException(
        "Please add OrchestrationChatOptions to the Prompt: new Prompt(\"message\", new OrchestrationChatOptions(config))");
  }

  @Nonnull
  private LocalPromptTemplate toPromptTemplate(@Nonnull final Prompt prompt) {
    val messages = toOrchestrationMessages(prompt.getInstructions());
    if (messages.length == 0) {
      throw new IllegalArgumentException("A prompt is required. Pass at least one message.");
    }
    return PromptTemplate.create(messages[0], Arrays.copyOfRange(messages, 1, messages.length));
  }

  @Nonnull
  private PromptTemplate resolveTemplate(
      @Nonnull final Prompt prompt, @Nonnull final OrchestrationChatOptions options) {
    final PromptTemplate configured = options.getPromptTemplate();
    if (configured instanceof LocalPromptTemplate local) {
      // Use the SDK template directly; Spring AI messages are ignored
      return options.applyTo(local);
    }
    if (configured instanceof PromptTemplateReference ref) {
      // References are opaque as tools/schema injection is not supported.
      // Spring AI messages are dropped when a reference is configured.
      return ref;
    }
    // No configured template: build from Spring AI messages
    return options.applyTo(toPromptTemplate(prompt));
  }

  @Nonnull
  private static com.sap.ai.sdk.orchestration.Message[] toOrchestrationMessages(
      @Nonnull final List<Message> messages) {
    final Function<Message, List<com.sap.ai.sdk.orchestration.Message>> mapper =
        msg ->
            switch (msg.getMessageType()) {
              case SYSTEM:
                yield List.of(new SystemMessage(msg.getText()));
              case USER:
                yield List.of(new UserMessage(msg.getText()));
              case ASSISTANT:
                val assistantMessage = new AssistantMessage(msg.getText());
                val springToolCalls =
                    ((org.springframework.ai.chat.messages.AssistantMessage) msg).getToolCalls();
                if (springToolCalls != null && !springToolCalls.isEmpty()) {
                  final List<MessageToolCall> sdkToolCalls =
                      springToolCalls.stream()
                          .map(OrchestrationChatModel::toOrchestrationToolCall)
                          .toList();
                  yield List.of(assistantMessage.withToolCalls(sdkToolCalls));
                }
                yield List.of(assistantMessage);
              case TOOL:
                val toolResponses = ((ToolResponseMessage) msg).getResponses();
                yield toolResponses.stream()
                    .map(r ->
                        (com.sap.ai.sdk.orchestration.Message)
                            new ToolMessage(r.id(), r.responseData()))
                    .toList();
            };
    return messages.stream()
        .map(mapper)
        .flatMap(List::stream)
        .toArray(com.sap.ai.sdk.orchestration.Message[]::new);
  }

  @Nonnull
  private static MessageToolCall toOrchestrationToolCall(@Nonnull final ToolCall toolCall) {
    return MessageToolCall.create()
        .id(toolCall.id())
        .type(FUNCTION)
        .function(
            MessageToolCallFunction.create().name(toolCall.name()).arguments(toolCall.arguments()));
  }
}
