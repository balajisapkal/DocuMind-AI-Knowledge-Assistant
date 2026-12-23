package com.documind.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * @param documentId the document to search, or null for all documents
 * @param conversationId the conversation to continue, or null to start one
 */
public record ChatRequest(
        @NotBlank(message = "Question must not be empty.")
        @Size(max = 1000, message = "Question must be at most 1000 characters.")
        String question,
        UUID documentId,
        UUID conversationId) {
}
