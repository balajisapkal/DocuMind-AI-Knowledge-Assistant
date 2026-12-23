package com.documind.client;

import com.documind.dto.RagHealthResponse;
import com.documind.exception.ApiException;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/** Reported as "ragService" in /actuator/health. */
@Component
public class RagServiceHealthIndicator implements HealthIndicator {

    private final RagServiceClient ragServiceClient;

    public RagServiceHealthIndicator(RagServiceClient ragServiceClient) {
        this.ragServiceClient = ragServiceClient;
    }

    @Override
    public Health health() {
        try {
            RagHealthResponse response = ragServiceClient.health();
            boolean ok = response != null && "ok".equals(response.status());
            return ok ? Health.up().build() : Health.down().build();
        } catch (ApiException ex) {
            return Health.down(ex).build();
        }
    }
}
