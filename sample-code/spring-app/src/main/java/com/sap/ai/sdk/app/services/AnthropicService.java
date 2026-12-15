package com.sap.ai.sdk.app.services;

import static com.sap.ai.sdk.foundationmodels.anthropic.AnthropicModel.CLAUDE_45_HAIKU;

import com.anthropic.core.http.StreamResponse;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.RawMessageStreamEvent;
import com.sap.ai.sdk.foundationmodels.anthropic.AiCoreAnthropicClient;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nonnull;
import org.springframework.stereotype.Service;

/** Service class for Anthropic service using latest convenience api. */
@Service
public class AnthropicService {

  /**
   * Send message into a new chat to Anthropic assistant.
   *
   * @param userMessage the prompt to send to the assistant.
   * @return the assistant message response.
   */
  @Nonnull
  public Message sendMessage(@Nonnull final String userMessage) {
    return AiCoreAnthropicClient.forModel(CLAUDE_45_HAIKU)
        .messages()
        .create(
            MessageCreateParams.builder()
                .model(CLAUDE_45_HAIKU.name())
                .maxTokens(1000)
                .addUserMessage(userMessage)
                .build());
  }

  /**
   * Send message into a new chat to Anthropic assistant asynchronously.
   *
   * @param userMessage the prompt to send to the assistant.
   * @return a future completing with the assistant message response.
   */
  @Nonnull
  public CompletableFuture<Message> sendMessageAsync(@Nonnull final String userMessage) {
    return AiCoreAnthropicClient.forModel(CLAUDE_45_HAIKU)
        .messagesAsync()
        .create(
            MessageCreateParams.builder()
                .model(CLAUDE_45_HAIKU.name())
                .maxTokens(1000)
                .addUserMessage(userMessage)
                .build());
  }

  /**
   * Asynchronous stream of an Anthropic chat request.
   *
   * @param userMessage the message to send to the assistant.
   * @return the emitter that streams the assistant message response.
   */
  @Nonnull
  public StreamResponse<RawMessageStreamEvent> sendMessageStreamResponse(
      @Nonnull final String userMessage) {
    return AiCoreAnthropicClient.forModel(CLAUDE_45_HAIKU)
        .messages()
        .createStreaming(
            MessageCreateParams.builder()
                .model(CLAUDE_45_HAIKU.name())
                .maxTokens(2000)
                .addUserMessage(userMessage)
                .build());
  }
}
