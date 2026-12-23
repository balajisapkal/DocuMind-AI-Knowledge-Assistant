package com.documind.service;

import com.documind.client.RagServiceClient;
import com.documind.dto.ChatRequest;
import com.documind.dto.ChatResponse;
import com.documind.dto.ConversationResponse;
import com.documind.dto.MessageResponse;
import com.documind.dto.RagQueryRequest;
import com.documind.dto.RagQueryResponse;
import com.documind.dto.SourceResponse;
import com.documind.entity.Document;
import com.documind.entity.DocumentStatus;
import com.documind.exception.ApiException;
import com.documind.repository.ConversationRepository;
import com.documind.repository.DocumentRepository;
import com.documind.repository.MessageRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ChatService {

    private final ChatRateLimiter rateLimiter;
    private final RagServiceClient ragService;
    private final ConversationStore store;
    private final DocumentRepository documents;
    private final ConversationRepository conversations;
    private final MessageRepository messages;

    public ChatService(ChatRateLimiter rateLimiter, RagServiceClient ragService, ConversationStore store,
            DocumentRepository documents, ConversationRepository conversations, MessageRepository messages) {
        this.rateLimiter = rateLimiter;
        this.ragService = ragService;
        this.store = store;
        this.documents = documents;
        this.conversations = conversations;
        this.messages = messages;
    }

    /** If no answer can be produced, nothing is saved and the user can ask again. */
    public ChatResponse ask(UUID userId, ChatRequest request) {
        rateLimiter.countQuestion(userId);
        String question = request.question().strip();
        List<RagQueryRequest.Turn> memory = request.conversationId() == null
                ? List.of()
                : store.memory(userId, request.conversationId());
        if (request.documentId() != null) {
            requireReady(userId, request.documentId());
        }

        RagQueryResponse answer = ragService.query(
                new RagQueryRequest(question, userId, request.documentId(), memory));
        UUID conversationId = store.save(
                userId, request.conversationId(), request.documentId(), question, answer);

        List<SourceResponse> sources = answer.sources().stream()
                .map(s -> new SourceResponse(s.document(), s.page(), s.chunk(), s.score()))
                .toList();
        return new ChatResponse(
                answer.answer(), sources, answer.grounded(), answer.blocked(), answer.reason(), conversationId);
    }

    public List<ConversationResponse> history(UUID userId) {
        return conversations.findByUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(ConversationResponse::from)
                .toList();
    }

    public List<MessageResponse> messages(UUID userId, UUID conversationId) {
        if (!conversations.existsByIdAndUserId(conversationId, userId)) {
            throw ConversationStore.notFound();
        }
        return messages.findByConversationIdOrderBySeq(conversationId).stream().map(MessageResponse::from).toList();
    }

    private void requireReady(UUID userId, UUID documentId) {
        Document document = documents.findByIdAndUserId(documentId, userId)
                .orElseThrow(DocumentService::notFound);
        if (document.getStatus() != DocumentStatus.READY) {
            throw new ApiException(HttpStatus.CONFLICT, "DOCUMENT_NOT_READY",
                    "This document is not ready for questions.");
        }
    }
}
