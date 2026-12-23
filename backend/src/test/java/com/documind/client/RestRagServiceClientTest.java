package com.documind.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.documind.client.RagServiceClient.IngestCommand;
import com.documind.config.RagServiceProperties;
import com.documind.config.RequestIdFilter;
import com.documind.dto.RagQueryRequest;
import com.documind.dto.RagQueryResponse;
import com.documind.exception.ApiException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

/** Uses a real local HTTP server so that timeouts and headers are exercised for real. */
class RestRagServiceClientTest {

    private static final String API_KEY = "test-internal-key-123";

    private static final UUID DOCUMENT_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();

    private HttpServer server;
    private RestRagServiceClient client;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.start();
        URI baseUrl = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        RagServiceProperties properties = new RagServiceProperties(
                baseUrl, API_KEY, Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ofMillis(300),
                Duration.ofSeconds(1));
        RagClientConfig config = new RagClientConfig();
        client = new RestRagServiceClient(
                config.ragRestClient(RestClient.builder(), properties),
                config.ragHealthRestClient(RestClient.builder(), properties),
                config.ragIngestRestClient(RestClient.builder(), properties));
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

    @Test
    void ingest_ok_sendsAllFieldsAndReturnsChunkCount(@TempDir Path folder) throws IOException {
        AtomicReference<String> received = new AtomicReference<>();
        server.createContext("/ingest", exchange -> {
            received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            reply(exchange, 200, "{\"documentId\":\"" + DOCUMENT_ID + "\",\"chunkCount\":7}");
        });

        assertThat(client.ingest(command(folder))).isEqualTo(7);
        assertThat(received.get()).contains(
                DOCUMENT_ID.toString(), USER_ID.toString(), "नीति.txt", "Content-Type: text/plain", "file content");
    }

    @Test
    void ingest_unreadableDocument_passesOnTheReason(@TempDir Path folder) throws IOException {
        server.createContext("/ingest", exchange -> reply(exchange, 422,
                "{\"status\":422,\"code\":\"NO_TEXT_FOUND\",\"message\":\"No text was found.\",\"fieldErrors\":[]}"));
        IngestCommand command = command(folder);

        assertFailure(() -> client.ingest(command), HttpStatus.UNPROCESSABLE_ENTITY, "NO_TEXT_FOUND");
    }

    @ParameterizedTest
    @CsvSource({"422, VALIDATION_FAILED", "401, UNAUTHORIZED", "500, INTERNAL_ERROR"})
    void ingest_internalProblem_isNotShownToTheUser(int status, String code, @TempDir Path folder)
            throws IOException {
        server.createContext("/ingest", exchange -> reply(exchange, status,
                "{\"status\":" + status + ",\"code\":\"" + code + "\",\"message\":\"x\",\"fieldErrors\":[]}"));
        IngestCommand command = command(folder);

        assertFailure(() -> client.ingest(command), HttpStatus.SERVICE_UNAVAILABLE, "RAG_SERVICE_UNAVAILABLE");
    }

    @Test
    void deleteDocument_sendsDocumentAndOwner() {
        AtomicReference<String> request = new AtomicReference<>();
        server.createContext("/documents", exchange -> {
            request.set(exchange.getRequestMethod() + " " + exchange.getRequestURI());
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });

        client.deleteDocument(DOCUMENT_ID, USER_ID);

        assertThat(request).hasValue("DELETE /documents/" + DOCUMENT_ID + "?userId=" + USER_ID);
    }

    @Test
    void query_ok_sendsQuestionAndReadsAnswer() {
        AtomicReference<String> received = new AtomicReference<>();
        server.createContext("/query", exchange -> {
            received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            reply(exchange, 200, "{\"answer\":\"24 days.\",\"sources\":[{\"documentId\":\"" + DOCUMENT_ID
                    + "\",\"document\":\"a.pdf\",\"page\":1,\"chunk\":2,\"score\":0.8}],"
                    + "\"grounded\":true,\"blocked\":false,\"reason\":null}");
        });

        RagQueryResponse response = client.query(query());

        assertThat(response).isEqualTo(new RagQueryResponse("24 days.",
                List.of(new RagQueryResponse.Source(DOCUMENT_ID, "a.pdf", 1, 2, 0.8)), true, false, null));
        assertThat(received.get()).contains("\"userId\":\"" + USER_ID + "\"",
                "\"chatHistory\":[{\"role\":\"user\",\"content\":\"Hi\"}]");
    }

    @Test
    void query_timeoutInsideRagService_isReportedAsTimeout() {
        server.createContext("/query", exchange -> reply(exchange, 504,
                "{\"status\":504,\"code\":\"QUERY_TIMEOUT\",\"message\":\"Too slow.\",\"fieldErrors\":[]}"));

        assertFailure(() -> client.query(query()), HttpStatus.GATEWAY_TIMEOUT, "QUERY_TIMEOUT");
    }

    @Test
    void query_unusableReply_isReportedAsUnavailable() {
        server.createContext("/query", exchange -> reply(exchange, 200, "{}"));

        assertFailure(() -> client.query(query()), HttpStatus.SERVICE_UNAVAILABLE, "RAG_SERVICE_UNAVAILABLE");
    }

    private static RagQueryRequest query() {
        return new RagQueryRequest("How many?", USER_ID, null, List.of(new RagQueryRequest.Turn("user", "Hi")));
    }

    private static IngestCommand command(Path folder) throws IOException {
        Path file = Files.writeString(folder.resolve("upload"), "file content");
        return new IngestCommand(DOCUMENT_ID, USER_ID, "नीति.txt", "text/plain", file);
    }

    private void assertFailure(HttpStatus status, String code) {
        assertFailure(client::health, status, code);
    }

    private static void assertFailure(ThrowingCallable call, HttpStatus status, String code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ApiException.class, ex -> {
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
