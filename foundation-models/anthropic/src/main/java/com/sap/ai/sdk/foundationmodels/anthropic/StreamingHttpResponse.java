package com.sap.ai.sdk.foundationmodels.anthropic;

import com.anthropic.core.http.Headers;
import com.anthropic.core.http.HttpResponse;
import com.sap.ai.sdk.core.JacksonConfiguration;
import com.sap.cloud.sdk.cloudplatform.thread.ThreadContextExecutors;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import javax.annotation.Nonnull;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.core5.http.ClassicHttpResponse;

@Slf4j
@SuppressWarnings(
    "PMD.CloseResource") // This class itself does not create closeable resources, only pipes
// existing
record StreamingHttpResponse(
    int statusCode,
    @Nonnull Headers headers,
    @Nonnull InputStream body,
    @Nonnull ClassicHttpResponse apacheResponse)
    implements HttpResponse {

  @Override
  public void close() {
    try {
      body.close();
    } catch (final IOException e) {
      log.debug("Failed to close streaming response body", e);
    }
    try {
      apacheResponse.close();
    } catch (final IOException e) {
      log.debug("Failed to close streaming response connection", e);
    }
  }

  static StreamingHttpResponse fromApacheResponse(@Nonnull final ClassicHttpResponse apacheResponse)
      throws IOException {
    final var statusCode = apacheResponse.getCode();
    final var builder = Headers.builder();
    for (final var header : apacheResponse.getHeaders()) {
      builder.put(header.getName(), header.getValue());
    }
    final var headers = builder.build();
    final var rawStream =
        apacheResponse.getEntity() != null
            ? apacheResponse.getEntity().getContent()
            : InputStream.nullInputStream();
    final var rewritten = rewriteBedrockSseToAnthropicSse(rawStream);
    return new StreamingHttpResponse(statusCode, headers, rewritten, apacheResponse);
  }

  /**
   * SAP's Bedrock endpoint emits {@code data:} lines with no {@code event:} field. The Anthropic
   * SDK's SSE parser requires {@code event:} lines and drops events without one. This method wraps
   * the raw stream and injects {@code event: <type>} before each {@code data:} line, reading the
   * type from the JSON payload.
   */
  @Nonnull
  private static InputStream rewriteBedrockSseToAnthropicSse(@Nonnull final InputStream raw)
      throws IOException {
    final var piped = new PipedInputStream(8192);
    final var out = new PipedOutputStream(piped);
    final var writer = new PrintWriter(out, false, StandardCharsets.UTF_8);
    final var reader = new BufferedReader(new InputStreamReader(raw, StandardCharsets.UTF_8));
    final var mapper = JacksonConfiguration.getDefaultObjectMapper();

    ThreadContextExecutors.getExecutor()
        .execute(() -> {
          try (raw;
              out;
              writer;
              reader) {
            String line;
            while ((line = reader.readLine()) != null) {
              if (line.startsWith("data:")) {
                final var data = line.substring(5).stripLeading();
                if (!data.equals("[DONE]")) {
                  try {
                    final var node = mapper.readTree(data);
                    final var type = node.path("type").asText(null);
                    if (type != null) {
                      writer.print("event: " + type + "\n");
                    }
                  } catch (final IOException ignored) {
                    // non-JSON data line — emit as-is without event prefix
                  }
                }
              }
              writer.print(line + "\n");
            }
            writer.flush();
          } catch (final IOException e) {
            log.debug("Error rewriting Bedrock SSE stream", e);
          }
        });

    return piped;
  }
}
