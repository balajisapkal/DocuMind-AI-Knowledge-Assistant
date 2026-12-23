package com.documind.dto;

import java.util.List;
import java.util.UUID;

public record RagQueryRequest(String question, UUID userId, UUID documentId, List<Turn> chatHistory) {

    /** @param role "user" or "assistant" */
    public record Turn(String role, String content) {
    }

    /** Keeps the conversation out of logs. */
    @Override
    public String toString() {
        return "RagQueryRequest[userId=" + userId + "]";
    }
}
