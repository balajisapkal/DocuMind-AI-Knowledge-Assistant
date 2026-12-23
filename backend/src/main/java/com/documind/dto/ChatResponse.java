package com.documind.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.UUID;

/** @param reason why the question was blocked; left out otherwise */
public record ChatResponse(
        String answer,
        List<SourceResponse> sources,
        boolean grounded,
        boolean blocked,
        @JsonInclude(JsonInclude.Include.NON_NULL) String reason,
        UUID conversationId) {
}
