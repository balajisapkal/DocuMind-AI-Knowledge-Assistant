package com.documind.client;

import com.documind.dto.ApiError;
import com.documind.dto.RagHealthResponse;
import com.documind.dto.RagIngestResponse;
import com.documind.dto.RagQueryRequest;
import com.documind.dto.RagQueryResponse;
import com.documind.exception.ApiException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class RestRagServiceClient implements RagServiceClient {

    private final RestClient client;
    private final RestClient healthClient;
    private final RestClient ingestClient;

    public RestRagServiceClient(
            @Qualifier("ragRestClient") RestClient client,
            @Qualifier("ragHealthRestClient") RestClient healthClient,
            @Qualifier("ragIngestRestClient") RestClient ingestClient) {
        this.client = client;
        this.healthClient = healthClient;
        this.ingestClient = ingestClient;
    }

    @Override
    public RagHealthResponse health() {
        return call(() -> healthClient.get().uri("/health").retrieve().body(RagHealthResponse.class));
    }

    @Override
    public int ingest(IngestCommand command) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("documentId", command.documentId().toString());
        body.add("userId", command.userId().toString());
        // Sent as its own UTF-8 field, because file part headers are unreliable for non-ASCII names.
        body.add("filename", part(command.filename(), new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8)));
        body.add("file", part(new FileSystemResource(command.file()), MediaType.parseMediaType(command.contentType())));

        RagIngestResponse response = call(() -> ingestClient.post()
                .uri("/ingest")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(RagIngestResponse.class));
        if (response == null) {
            throw unavailable(null);
        }
        return response.chunkCount();
    }

    @Override
    public void deleteDocument(UUID documentId, UUID userId) {
        call(() -> client.delete()
                .uri("/documents/{id}?userId={userId}", documentId, userId)
                .retrieve()
                .toBodilessEntity());
    }

    @Override
    public RagQueryResponse query(RagQueryRequest request) {
        RagQueryResponse response = call(() -> client.post()
                .uri("/query")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(RagQueryResponse.class));
        if (response == null || response.answer() == null || response.sources() == null) {
            throw unavailable(null);
        }
        return response;
    }

    private static HttpEntity<Object> part(Object content, MediaType type) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(type);
        return new HttpEntity<>(content, headers);
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (ResourceAccessException ex) {
            if (ex.getCause() instanceof HttpTimeoutException
                    && !(ex.getCause() instanceof HttpConnectTimeoutException)) {
                throw new ApiException(HttpStatus.GATEWAY_TIMEOUT, "RAG_SERVICE_TIMEOUT",
                        "The assistant took too long to respond. Please try again.", ex);
            }
            throw unavailable(ex);
        } catch (RestClientResponseException ex) {
            throw translate(ex);
        } catch (RestClientException ex) {
            throw unavailable(ex);
        }
    }

    /** Passes on what the RAG service says about the document; hides everything else. */
    private static ApiException translate(RestClientResponseException ex) {
        int status = ex.getStatusCode().value();
        if (status == 413 || status == 415 || status == 422 || status == 504) {
            ApiError error = readError(ex);
            if (error != null && error.code() != null && !"VALIDATION_FAILED".equals(error.code())) {
                return new ApiException(HttpStatus.valueOf(status), error.code(), error.message(), ex);
            }
        }
        return unavailable(ex);
    }

    private static ApiError readError(RestClientResponseException ex) {
        try {
            return ex.getResponseBodyAs(ApiError.class);
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    private static ApiException unavailable(RestClientException cause) {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "RAG_SERVICE_UNAVAILABLE",
                "The assistant is temporarily unavailable. Please try again later.", cause);
    }
}
