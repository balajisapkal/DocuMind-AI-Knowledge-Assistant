package com.documind.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** @param questionsPerMinute limit for each user */
@Validated
@ConfigurationProperties("documind.chat")
public record ChatProperties(@Min(1) int questionsPerMinute) {
}
