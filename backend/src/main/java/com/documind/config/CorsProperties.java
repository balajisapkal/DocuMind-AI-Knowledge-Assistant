package com.documind.config;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("documind.cors")
public record CorsProperties(@NotNull List<String> allowedOrigins) {
}
