package com.documind.dto;

import com.documind.entity.Conversation;
import java.time.Instant;
import java.util.UUID;

public record ConversationResponse(UUID id, String title, UUID documentId, Instant createdAt, Instant updatedAt) {

    public static ConversationResponse from(Conversation conversation) {
        return new ConversationResponse(
                conversation.getId(),
                conversation.getTitle(),
                conversation.getDocumentId(),
                conversation.getCreatedAt(),
                conversation.getUpdatedAt());
    }
}
