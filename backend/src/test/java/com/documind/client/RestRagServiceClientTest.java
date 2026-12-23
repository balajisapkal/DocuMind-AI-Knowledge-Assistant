package com.documind.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.documind.config.RagServiceProperties;
import com.documind.config.RequestIdFilter;
import com.documind.exception.ApiException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

/** Uses a real local HTTP server so that timeouts and headers are exercised for real. */
class RestRagServiceClientTest {

    private static final String API_KEY = "test-internal-key-123";

    private HttpServer server;
    private RestRagServiceClient client;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.start();
        URI baseUrl = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        RagServiceProperties properties = new RagServiceProperties(
                baseUrl, API_KEY, Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ofMillis(300));
        client = new RestRagServiceClient(
                new RagClientConfig().ragHealthRestClient(RestClient.builder(), properties));
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
        server.stop(0);
    }

    @Test
    void health_ok_returnsBodyAndSendsKeyAndRequestId() {
        AtomicReference<String> key = new AtomicReference<>();
        AtomicReference<String> requestId = new AtomicReference<>();
        server.createContext("/health", exchange -> {
            key.set(exchange.getRequestHeaders().getFirst(RagClientConfig.API_KEY_HEADER));
            requestId.set(exchange.getRequestHeaders().getFirst(RequestIdFilter.HEADER));
            reply(exchange, 200, "{\"status\":\"ok\",\"service\":\"rag\",\"version\":\"0.1.0\"}");
        });
        MDC.put(RequestIdFilter.MDC_KEY, "abc-123");

        assertThat(client.health().status()).isEqualTo("ok");
        assertThat(key).hasValue(API_KEY);
        assertThat(requestId).hasValue("abc-123");
    }

    @Test
    void health_serverError_isReportedAsUnavailable() {
        server.createContext("/health", exchange -> reply(exchange, 500, "{}"));

        assertFailure(HttpStatus.SERVICE_UNAVAILABLE, "RAG_SERVICE_UNAVAILABLE");
    }

    @Test
    void health_slowResponse_isReportedAsTimeout() {
        server.createContext("/health", exchange -> {
            try {
                Thread.sleep(800);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            reply(exchange, 200, "{}");
        });

        assertFailure(HttpStatus.GATEWAY_TIMEOUT, "RAG_SERVICE_TIMEOUT");
    }

    @Test
    void health_nothingListening_isReportedAsUnavailable() {
        server.stop(0);

        assertFailure(HttpStatus.SERVICE_UNAVAILABLE, "RAG_SERVICE_UNAVAILABLE");
    }

    private void assertFailure(HttpStatus status, String code) {
        assertThatThrownBy(client::health).isInstanceOfSatisfying(ApiException.class, ex -> {
            assertThat(ex.getStatus()).isEqualTo(status);
            assertThat(ex.getCode()).isEqualTo(code);
        });
    }

    private static void reply(HttpExchange exchange, int status, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }
}
