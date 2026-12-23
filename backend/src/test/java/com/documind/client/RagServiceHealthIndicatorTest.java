package com.documind.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.documind.dto.RagHealthResponse;
import com.documind.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Status;
import org.springframework.http.HttpStatus;

class RagServiceHealthIndicatorTest {

    private final RagServiceClient client = mock(RagServiceClient.class);
    private final RagServiceHealthIndicator indicator = new RagServiceHealthIndicator(client);

    @Test
    void health_serviceOk_isUp() {
        when(client.health()).thenReturn(new RagHealthResponse("ok", "rag", "0.1.0"));

        assertThat(indicator.health().getStatus()).isEqualTo(Status.UP);
    }

    @Test
    void health_unexpectedStatus_isDown() {
        when(client.health()).thenReturn(new RagHealthResponse("starting", "rag", "0.1.0"));

        assertThat(indicator.health().getStatus()).isEqualTo(Status.DOWN);
    }

    @Test
    void health_callFails_isDown() {
        when(client.health()).thenThrow(
                new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "RAG_SERVICE_UNAVAILABLE", "Unavailable"));

        assertThat(indicator.health().getStatus()).isEqualTo(Status.DOWN);
    }
}
