package com.documind.dto;

import java.util.List;
import java.util.UUID;

public record RagQueryResponse(
        String answer, List<Source> sources, boolean grounded, boolean blocked, String reason) {

    public record Source(UUID documentId, String document, Integer page, Integer chunk, double score) {
    }

    /** Keeps the answer out of logs. */
    @Override
    public String toString() {
        return "RagQueryResponse[grounded=" + grounded + ", blocked=" + blocked + "]";
    }
}
