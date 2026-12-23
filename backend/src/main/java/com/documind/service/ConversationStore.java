package com.documind.service;

import com.documind.dto.RagQueryRequest;
import com.documind.dto.RagQueryResponse;
import com.documind.entity.Conversation;
import com.documind.entity.Message;
import com.documind.entity.MessageRole;
import com.documind.entity.MessageSource;
import com.documind.exception.ApiException;
import com.documind.repository.ConversationRepository;
import com.documind.repository.DocumentRepository;
import com.documind.repository.MessageRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** The database side of a chat. Separate from ChatService, so no transaction is open during LLM calls. */
@Component
public class ConversationStore {

    private static final int MEMORY_MESSAGES = 6;
    private static final int MAX_TITLE_LENGTH = 80;

    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final DocumentRepository documents;
    private final Clock clock;

    public ConversationStore(ConversationRepository conversations, MessageRepository messages,
            DocumentRepository documents, Clock clock) {
        this.conversations = conversations;
        this.messages = messages;
        this.documents = documents;
        this.clock = clock;
    }

    /** What the agents may remember, oldest first. Refused questions are left out. */
    @Transactional(readOnly = true)
    public List<RagQueryRequest.Turn> memory(UUID userId, UUID conversationId) {
        if (!conversations.existsByIdAndUserId(conversationId, userId)) {
            throw notFound();
        }
        List<Message> latest = messages.findByConversationIdAndBlockedFalseOrderBySeqDesc(
                conversationId, Limit.of(MEMORY_MESSAGES));
        return IntStream.rangeClosed(1, latest.size())
                .mapToObj(i -> latest.get(latest.size() - i))
                .map(message -> new RagQueryRequest.Turn(
                        message.getRole() == MessageRole.USER ? "user" : "assistant", message.getContent()))
                .toList();
    }

    /**
     * Saves a question with its answer.
     *
     * @param conversationId null to start a conversation
     * @return the ID of the conversation
     */
    @Transactional
    public UUID save(UUID userId, UUID conversationId, UUID documentId, String question, RagQueryResponse answer) {
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        Conversation conversation = conversationId == null
                ? conversations.save(new Conversation(userId, toTitle(question), now))
                : conversations.findByIdAndUserId(conversationId, userId).orElseThrow(ConversationStore::notFound);
        conversation.recordQuestion(ifStillThere(documentId, userId), now);

        String blockReason = answer.blocked() ? answer.reason() : null;
        List<MessageSource> sources = answer.sources().stream()
                .map(source -> new MessageSource(ifStillThere(source.documentId(), userId),
                        source.document(), source.page(), source.chunk(), source.score()))
                .toList();
        messages.save(Message.question(conversation.getId(), question, blockReason, now));
        messages.save(Message.answer(
                conversation.getId(), answer.answer(), answer.grounded(), blockReason, sources, now));
        return conversation.getId();
    }

    /** The document can be deleted while the question is being answered. */
    private UUID ifStillThere(UUID documentId, UUID userId) {
        return documentId != null && documents.findByIdAndUserId(documentId, userId).isPresent() ? documentId : null;
    }

    private static String toTitle(String question) {
        String line = question.replaceAll("\\s+", " ");
        if (line.length() <= MAX_TITLE_LENGTH) {
            return line;
        }
        // Emoji and some letters take two chars; do not cut one in half.
        int end = Character.isHighSurrogate(line.charAt(MAX_TITLE_LENGTH - 1))
                ? MAX_TITLE_LENGTH - 1 : MAX_TITLE_LENGTH;
        return line.substring(0, end).strip() + "…";
    }

    static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "CONVERSATION_NOT_FOUND", "The conversation was not found.");
    }
}
