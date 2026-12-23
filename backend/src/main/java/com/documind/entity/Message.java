package com.documind.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** One question or answer. Never changed after it is saved. */
@Entity
@Table(name = "messages")
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36, nullable = false, updatable = false)
    private UUID id;

    /** Assigned by the database; defines the order of messages. */
    @Column(insertable = false, updatable = false)
    private Long seq;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "conversation_id", length = 36, nullable = false, updatable = false)
    private UUID conversationId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20, updatable = false)
    private MessageRole role;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(nullable = false, updatable = false)
    private String content;

    /** Null for questions. */
    @Column(updatable = false)
    private Boolean grounded;

    /** True for a refused question and for its refusal. */
    @Column(nullable = false, updatable = false)
    private boolean blocked;

    @Column(name = "block_reason", length = 50, updatable = false)
    private String blockReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(cascade = CascadeType.ALL)
    @JoinColumn(name = "message_id", nullable = false, updatable = false)
    @OrderBy("score DESC")
    private List<MessageSource> sources = new ArrayList<>();

    protected Message() {
        // Required by JPA
    }

    private Message(UUID conversationId, MessageRole role, String content, Boolean grounded, String blockReason,
            Instant now) {
        this.conversationId = conversationId;
        this.role = role;
        this.content = content;
        this.grounded = grounded;
        this.blocked = blockReason != null;
        this.blockReason = blockReason;
        this.createdAt = now;
    }

    /** @param blockReason null if the question was allowed */
    public static Message question(UUID conversationId, String content, String blockReason, Instant now) {
        return new Message(conversationId, MessageRole.USER, content, null, blockReason, now);
    }

    /** @param blockReason null if the question was allowed */
    public static Message answer(UUID conversationId, String content, boolean grounded, String blockReason,
            List<MessageSource> sources, Instant now) {
        Message message = new Message(conversationId, MessageRole.ASSISTANT, content, grounded, blockReason, now);
        message.sources.addAll(sources);
        return message;
    }

    public UUID getId() {
        return id;
    }

    public MessageRole getRole() {
        return role;
    }

    public String getContent() {
        return content;
    }

    public Boolean getGrounded() {
        return grounded;
    }

    public boolean isBlocked() {
        return blocked;
    }

    public String getBlockReason() {
        return blockReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<MessageSource> getSources() {
        return sources;
    }
}
