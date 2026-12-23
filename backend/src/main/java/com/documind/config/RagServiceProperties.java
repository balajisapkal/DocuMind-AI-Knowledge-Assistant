package com.documind.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Connection settings for the Python RAG service. */
@Validated
@ConfigurationProperties("documind.rag-service")
public record RagServiceProperties(
        @NotNull URI baseUrl,
        @NotNull @Size(min = 16) String apiKey,
        @NotNull Duration connectTimeout,
        @NotNull Duration readTimeout,
        @NotNull Duration healthTimeout,
        @NotNull Duration ingestTimeout) {

    /** Keeps the key out of logs. */
    @Override
    public String toString() {
        return "RagServiceProperties[baseUrl=" + baseUrl + "]";
    }
}
