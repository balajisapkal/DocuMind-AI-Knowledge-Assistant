package com.documind.dto;

import java.util.UUID;

public record RagIngestResponse(UUID documentId, int chunkCount) {
}
