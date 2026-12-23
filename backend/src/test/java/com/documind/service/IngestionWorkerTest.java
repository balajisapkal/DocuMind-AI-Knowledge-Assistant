package com.documind.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.documind.client.RagServiceClient;
import com.documind.entity.Document;
import com.documind.entity.DocumentStatus;
import com.documind.exception.ApiException;
import com.documind.repository.DocumentRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.http.HttpStatus;

class IngestionWorkerTest {

    @TempDir
    private Path folder;

    private final RagServiceClient ragService = mock(RagServiceClient.class);
    private final DocumentRepository documents = mock(DocumentRepository.class);
    private final Document document = new Document(UUID.randomUUID(), "a.txt", "text/plain", 4);
    private final IngestionWorker worker = new IngestionWorker(ragService, documents, new SyncTaskExecutor());
    private Path file;

    @BeforeEach
    void setUp() throws IOException {
        file = Files.writeString(folder.resolve("upload"), "text");
        when(documents.findById(any())).thenReturn(Optional.of(document));
    }

    @Test
    void submit_success_marksReadyAndDeletesTheFile() {
        when(ragService.ingest(any())).thenReturn(3);

        worker.submit(document, file);

        assertThat(document.getStatus()).isEqualTo(DocumentStatus.READY);
        assertThat(document.getChunkCount()).isEqualTo(3);
        assertThat(file).doesNotExist();
        verify(documents).save(document);
    }

    @Test
    void submit_knownFailure_showsTheReason() {
        when(ragService.ingest(any())).thenThrow(
                new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "NO_TEXT_FOUND", "No text was found."));

        worker.submit(document, file);

        assertThat(document.getStatus()).isEqualTo(DocumentStatus.FAILED);
        assertThat(document.getErrorMessage()).isEqualTo("No text was found.");
        assertThat(file).doesNotExist();
    }

    @Test
    void submit_unexpectedFailure_hidesTheDetail() {
        when(ragService.ingest(any())).thenThrow(new IllegalStateException("secret detail"));

        worker.submit(document, file);

        assertThat(document.getStatus()).isEqualTo(DocumentStatus.FAILED);
        assertThat(document.getErrorMessage()).doesNotContain("secret detail");
        assertThat(file).doesNotExist();
    }

    @Test
    void startup_marksInterruptedDocumentsAsFailed() {
        when(documents.findByStatus(DocumentStatus.PROCESSING)).thenReturn(List.of(document));

        worker.afterSingletonsInstantiated();

        assertThat(document.getStatus()).isEqualTo(DocumentStatus.FAILED);
        verify(documents).saveAll(List.of(document));
    }
}
