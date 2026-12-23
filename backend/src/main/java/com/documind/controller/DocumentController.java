package com.documind.controller;

import com.documind.dto.DocumentResponse;
import com.documind.security.CurrentUserId;
import com.documind.service.DocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/documents")
@Tag(name = "Documents")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Upload a PDF or TXT file (max 10 MB) and start ingestion")
    public DocumentResponse upload(@CurrentUserId UUID userId, @RequestPart("file") MultipartFile file) {
        return documentService.upload(userId, file);
    }

    @GetMapping
    @Operation(summary = "List your documents with their status, newest first")
    public List<DocumentResponse> list(@CurrentUserId UUID userId) {
        return documentService.list(userId);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a document and its embeddings")
    public void delete(@CurrentUserId UUID userId, @PathVariable("id") UUID id) {
        documentService.delete(userId, id);
    }
}
