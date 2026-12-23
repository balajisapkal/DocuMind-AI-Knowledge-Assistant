package com.documind.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param workers documents processed at the same time
 * @param queueCapacity documents that may wait before uploads are refused
 */
@Validated
@ConfigurationProperties("documind.ingestion")
public record IngestionProperties(@Min(1) int workers, @Min(1) int queueCapacity) {
}
