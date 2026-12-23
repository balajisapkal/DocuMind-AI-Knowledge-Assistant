package com.documind.service;

import com.documind.client.RagServiceClient;
import com.documind.dto.DocumentResponse;
import com.documind.entity.Document;
import com.documind.entity.DocumentStatus;
import com.documind.exception.ApiException;
import com.documind.repository.DocumentRepository;
import com.documind.service.UploadValidator.ValidUpload;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Not transactional on purpose: calls to the RAG service must not hold a database connection, and a
 * new document must be committed before the background worker looks for it.
 */
@Service
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);

    private final DocumentRepository documents;
    private final UploadValidator validator;
    private final IngestionWorker worker;
    private final RagServiceClient ragService;

    public DocumentService(DocumentRepository documents, UploadValidator validator, IngestionWorker worker,
            RagServiceClient ragService) {
        this.documents = documents;
        this.validator = validator;
        this.worker = worker;
        this.ragService = ragService;
    }

    public DocumentResponse upload(UUID userId, MultipartFile file) {
        ValidUpload upload = validator.validate(file);
        Path copy = copyToTemporaryFile(file);
        Document document;
        try {
            document = documents.save(new Document(userId, upload.filename(), upload.contentType(), file.getSize()));
        } catch (RuntimeException ex) {
            IngestionWorker.deleteQuietly(copy);
            throw ex;
        }
        // Built before the worker starts, so the answer always says PROCESSING.
        DocumentResponse response = DocumentResponse.from(document);
        try {
            worker.submit(document, copy);
        } catch (TaskRejectedException ex) {
            IngestionWorker.deleteQuietly(copy);
            documents.delete(document);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "INGESTION_BUSY",
                    "Too many documents are being processed. Please try again in a few minutes.", ex);
        }
        log.info("Accepted document {} ({} bytes)", document.getId(), document.getSizeBytes());
        return response;
    }

    public List<DocumentResponse> list(UUID userId) {
        return documents.findByUserIdOrderByCreatedAtDesc(userId).stream().map(DocumentResponse::from).toList();
    }

    public void delete(UUID userId, UUID documentId) {
        Document document = documents.findByIdAndUserId(documentId, userId)
                .orElseThrow(DocumentService::notFound);
        if (document.getStatus() == DocumentStatus.PROCESSING) {
            throw new ApiException(HttpStatus.CONFLICT, "DOCUMENT_PROCESSING",
                    "The document is still being processed. Please try again when it is finished.");
        }
        // Embeddings first: if this fails the document stays listed and can be deleted again.
        ragService.deleteDocument(documentId, userId);
        documents.delete(document);
        log.info("Deleted document {}", documentId);
    }

    static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "DOCUMENT_NOT_FOUND", "The document was not found.");
    }

    private static Path copyToTemporaryFile(MultipartFile file) {
        Path copy = null;
        try {
            copy = Files.createTempFile("documind-", ".upload");
            file.transferTo(copy);
            return copy;
        } catch (IOException ex) {
            if (copy != null) {
                IngestionWorker.deleteQuietly(copy);
            }
            throw new UncheckedIOException(ex);
        }
    }
}
