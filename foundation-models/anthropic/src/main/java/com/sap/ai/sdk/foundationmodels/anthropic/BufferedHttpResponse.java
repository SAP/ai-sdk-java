package com.sap.ai.sdk.foundationmodels.anthropic;

import com.anthropic.core.http.Headers;
import com.anthropic.core.http.HttpResponse;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.annotation.Nonnull;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.io.entity.EntityUtils;

record BufferedHttpResponse(int statusCode, @Nonnull Headers headers, @Nonnull byte[] bodyBytes)
    implements HttpResponse {

  @Nonnull
  @Override
  public InputStream body() {
    return new ByteArrayInputStream(bodyBytes);
  }

  @Override
  public void close() {}

  static BufferedHttpResponse fromApacheResponse(@Nonnull final ClassicHttpResponse apacheResponse)
      throws IOException {
    try (apacheResponse) {
      final int statusCode = apacheResponse.getCode();
      final var builder = Headers.builder();
      for (final var header : apacheResponse.getHeaders()) {
        builder.put(header.getName(), header.getValue());
      }
      final var headers = builder.build();
      final var body =
          apacheResponse.getEntity() != null
              ? EntityUtils.toByteArray(apacheResponse.getEntity())
              : new byte[0];
      return new BufferedHttpResponse(statusCode, headers, body);
    }
  }
}
