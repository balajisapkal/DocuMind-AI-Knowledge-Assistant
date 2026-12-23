package com.documind.client;

import com.documind.dto.RagHealthResponse;
import com.documind.exception.ApiException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class RestRagServiceClient implements RagServiceClient {

    private final RestClient healthClient;

    public RestRagServiceClient(@Qualifier("ragHealthRestClient") RestClient healthClient) {
        this.healthClient = healthClient;
    }

    @Override
    public RagHealthResponse health() {
        return call(() -> healthClient.get().uri("/health").retrieve().body(RagHealthResponse.class));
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
        } catch (RestClientException ex) {
            throw unavailable(ex);
        }
    }

    private static ApiException unavailable(RestClientException cause) {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "RAG_SERVICE_UNAVAILABLE",
                "The assistant is temporarily unavailable. Please try again later.", cause);
    }
}
