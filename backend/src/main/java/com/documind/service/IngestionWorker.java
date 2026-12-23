package com.documind.service;

import com.documind.client.RagServiceClient;
import com.documind.client.RagServiceClient.IngestCommand;
import com.documind.entity.Document;
import com.documind.entity.DocumentStatus;
import com.documind.exception.ApiException;
import com.documind.repository.DocumentRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;

/** Sends uploaded files to the RAG service in the background and records the outcome. */
@Component
public class IngestionWorker implements SmartInitializingSingleton {

    private static final Logger log = LoggerFactory.getLogger(IngestionWorker.class);

    private final RagServiceClient ragService;
    private final DocumentRepository documents;
    private final TaskExecutor executor;

    public IngestionWorker(RagServiceClient ragService, DocumentRepository documents, TaskExecutor ingestionExecutor) {
        this.ragService = ragService;
        this.documents = documents;
        this.executor = ingestionExecutor;
    }

    /** Runs before the server accepts requests, so every PROCESSING document is a leftover. */
    @Override
    public void afterSingletonsInstantiated() {
        List<Document> interrupted = documents.findByStatus(DocumentStatus.PROCESSING);
        interrupted.forEach(document ->
                document.markFailed("Processing was interrupted. Please delete the document and upload it again."));
        documents.saveAll(interrupted);
        if (!interrupted.isEmpty()) {
            log.warn("Marked {} interrupted documents as failed", interrupted.size());
        }
    }

    /**
     * Takes over the file and deletes it when done.
     *
     * @throws org.springframework.core.task.TaskRejectedException if too many documents are waiting
     */
    public void submit(Document document, Path file) {
        IngestCommand command = new IngestCommand(
                document.getId(), document.getUserId(), document.getFilename(), document.getContentType(), file);
        executor.execute(() -> ingest(command));
    }

    private void ingest(IngestCommand command) {
        try {
            int chunks = ragService.ingest(command);
            update(command, document -> document.markReady(chunks));
            log.info("Document {} is ready with {} chunks", command.documentId(), chunks);
        } catch (ApiException ex) {
            log.warn("Document {} failed: {}", command.documentId(), ex.getCode());
            update(command, document -> document.markFailed(ex.getMessage()));
        } catch (RuntimeException ex) {
            log.error("Document {} failed unexpectedly", command.documentId(), ex);
            update(command, document -> document.markFailed("Something went wrong while processing this document."));
        } finally {
            deleteQuietly(command.file());
        }
    }

    private void update(IngestCommand command, Consumer<Document> change) {
        documents.findById(command.documentId()).ifPresent(document -> {
            change.accept(document);
            documents.save(document);
        });
    }

    static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ex) {
            log.warn("Could not delete temporary file {}", file, ex);
        }
    }
}
