package com.documind.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.documind.client.RagServiceClient;
import com.documind.entity.Document;
import com.documind.entity.DocumentStatus;
import com.documind.entity.User;
import com.documind.exception.ApiException;
import com.documind.repository.DocumentRepository;
import com.documind.repository.UserRepository;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Everything is real except the RAG service. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DocumentApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DocumentRepository documents;

    @Autowired
    private UserRepository users;

    @MockitoBean
    private RagServiceClient ragService;

    @MockitoSpyBean
    private com.documind.service.IngestionWorker worker;

    private UUID asha;
    private UUID ben;

    @BeforeEach
    void setUp() {
        documents.deleteAll();
        users.deleteAll();
        asha = users.save(new User("Asha", "asha@example.com", "hash")).getId();
        ben = users.save(new User("Ben", "ben@example.com", "hash")).getId();
    }

    @AfterEach
    void tearDown() {
        // A background task that is still running would recreate or miss rows.
        await().until(() -> documents.findByStatus(DocumentStatus.PROCESSING).isEmpty());
        documents.deleteAll();
        users.deleteAll();
    }

    @Test
    void upload_isProcessingFirstAndReadyAfterIngestion() throws Exception {
        CountDownLatch finish = new CountDownLatch(1);
        when(ragService.ingest(any())).thenAnswer(call -> {
            finish.await();
            return 2;
        });

        upload(asha, "notes.txt", "text")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.filename").value("notes.txt"))
                .andExpect(jsonPath("$.sizeBytes").value(4))
                .andExpect(jsonPath("$.status").value("PROCESSING"));
        UUID id = documents.findAll().get(0).getId();
        deleteAs(asha, id).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DOCUMENT_PROCESSING"));
        finish.countDown();

        await().until(() -> documents.findById(id).orElseThrow().getStatus() == DocumentStatus.READY);
        listAs(asha).andExpect(jsonPath("$[0].status").value("READY"))
                .andExpect(jsonPath("$[0].chunkCount").value(2));
    }

    @Test
    void upload_ragServiceDown_endsAsFailedWithReason() throws Exception {
        when(ragService.ingest(any())).thenThrow(unavailable());

        upload(asha, "notes.txt", "text").andExpect(status().isAccepted());

        await().until(() -> documents.findAll().get(0).getStatus() == DocumentStatus.FAILED);
        listAs(asha).andExpect(jsonPath("$[0].errorMessage").value("Unavailable"));
    }

    @Test
    void upload_wrongType_returns415AndStoresNothing() throws Exception {
        upload(asha, "image.png", "x").andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE_TYPE"));

        assertThat(documents.count()).isZero();
    }

    @Test
    void upload_queueFull_returns503AndStoresNothing() throws Exception {
        doThrow(new TaskRejectedException("full")).when(worker).submit(any(), any());

        upload(asha, "notes.txt", "text").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("INGESTION_BUSY"));

        assertThat(documents.count()).isZero();
    }

    @Test
    void upload_withoutFile_returns400() throws Exception {
        mockMvc.perform(multipart("/api/documents").with(user(asha))).andExpect(status().isBadRequest());
    }

    @Test
    void list_showsOnlyOwnDocumentsNewestFirst() throws Exception {
        saveReady(asha, "first.txt");
        // Two saves within one clock tick would have no defined order.
        Thread.sleep(50);
        saveReady(asha, "second.txt");
        saveReady(ben, "secret.txt");

        listAs(asha).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].filename").value("second.txt"));
    }

    @Test
    void delete_ownDocument_removesEmbeddingsAndMetadata() throws Exception {
        UUID id = saveReady(asha, "notes.txt");

        deleteAs(asha, id).andExpect(status().isNoContent());

        verify(ragService).deleteDocument(id, asha);
        assertThat(documents.existsById(id)).isFalse();
    }

    @Test
    void delete_anotherUsersDocument_returns404AndChangesNothing() throws Exception {
        UUID id = saveReady(ben, "secret.txt");

        deleteAs(asha, id).andExpect(status().isNotFound());

        verify(ragService, never()).deleteDocument(any(), any());
        assertThat(documents.existsById(id)).isTrue();
    }

    @Test
    void delete_ragServiceDown_returns503AndKeepsTheDocument() throws Exception {
        UUID id = saveReady(asha, "notes.txt");
        doThrow(unavailable()).when(ragService).deleteDocument(id, asha);

        deleteAs(asha, id).andExpect(status().isServiceUnavailable());

        assertThat(documents.existsById(id)).isTrue();
    }

    @Test
    void delete_malformedId_returns400() throws Exception {
        mockMvc.perform(delete("/api/documents/not-a-uuid").with(user(asha))).andExpect(status().isBadRequest());
    }

    @Test
    void allEndpoints_withoutToken_return401() throws Exception {
        mockMvc.perform(get("/api/documents")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/documents/" + UUID.randomUUID())).andExpect(status().isUnauthorized());
        mockMvc.perform(multipart("/api/documents").file(file("a.txt", "x"))).andExpect(status().isUnauthorized());
    }

    private UUID saveReady(UUID owner, String filename) {
        Document document = new Document(owner, filename, "text/plain", 4);
        document.markReady(1);
        return documents.save(document).getId();
    }

    private ResultActions upload(UUID userId, String filename, String content) throws Exception {
        return mockMvc.perform(multipart("/api/documents").file(file(filename, content)).with(user(userId)));
    }

    private ResultActions listAs(UUID userId) throws Exception {
        return mockMvc.perform(get("/api/documents").with(user(userId)));
    }

    private ResultActions deleteAs(UUID userId, UUID documentId) throws Exception {
        return mockMvc.perform(delete("/api/documents/{id}", documentId).with(user(userId)));
    }

    private static MockMultipartFile file(String filename, String content) {
        return new MockMultipartFile("file", filename, "application/octet-stream", content.getBytes());
    }

    private static JwtRequestPostProcessor user(UUID userId) {
        return jwt().jwt(token -> token.subject(userId.toString()));
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "RAG_SERVICE_UNAVAILABLE", "Unavailable");
    }
}
