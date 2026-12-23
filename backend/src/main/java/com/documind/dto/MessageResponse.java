package com.documind.dto;

import com.documind.entity.Message;
import com.documind.entity.MessageRole;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MessageResponse(
        UUID id,
        MessageRole role,
        String content,
        List<SourceResponse> sources,
        Boolean grounded,
        boolean blocked,
        Instant createdAt) {

    public static MessageResponse from(Message message) {
        return new MessageResponse(
                message.getId(),
                message.getRole(),
                message.getContent(),
                message.getSources().stream().map(SourceResponse::from).toList(),
                message.getGrounded(),
                message.isBlocked(),
                message.getCreatedAt());
    }
}
