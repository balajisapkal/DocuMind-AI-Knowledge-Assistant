package com.documind.client;

import com.documind.dto.RagHealthResponse;
import java.nio.file.Path;
import java.util.UUID;

/** Calls to the Python RAG service. Failures surface as {@code ApiException}. */
public interface RagServiceClient {

    RagHealthResponse health();

    /** Blocks until the document is stored, which can take minutes. Returns the chunk count. */
    int ingest(IngestCommand command);

    /** Succeeds even if there is nothing to remove. */
    void deleteDocument(UUID documentId, UUID userId);

    record IngestCommand(UUID documentId, UUID userId, String filename, String contentType, Path file) {
    }
}
