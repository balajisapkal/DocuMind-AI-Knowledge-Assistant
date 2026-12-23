package com.documind.client;

import com.documind.dto.RagHealthResponse;

/** Calls to the Python RAG service. Failures surface as {@code ApiException}. */
public interface RagServiceClient {

    RagHealthResponse health();
}
