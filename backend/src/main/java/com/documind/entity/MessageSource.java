package com.documind.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A passage cited by an answer. */
@Entity
@Table(name = "message_sources")
public class MessageSource {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36, nullable = false, updatable = false)
    private UUID id;

    /** Null once the document is deleted. */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "document_id", length = 36, updatable = false)
    private UUID documentId;

    @Column(name = "document_name", nullable = false, updatable = false)
    private String documentName;

    /** Null for TXT files. */
    @Column(updatable = false)
    private Integer page;

    @Column(name = "chunk_index", updatable = false)
    private Integer chunkIndex;

    @Column(nullable = false, updatable = false)
    private double score;

    protected MessageSource() {
        // Required by JPA
    }

    public MessageSource(UUID documentId, String documentName, Integer page, Integer chunkIndex, double score) {
        this.documentId = documentId;
        this.documentName = documentName;
        this.page = page;
        this.chunkIndex = chunkIndex;
        this.score = score;
    }

    public UUID getDocumentId() {
        return documentId;
    }

    public String getDocumentName() {
        return documentName;
    }

    public Integer getPage() {
        return page;
    }

    public Integer getChunkIndex() {
        return chunkIndex;
    }

    public double getScore() {
        return score;
    }
}
