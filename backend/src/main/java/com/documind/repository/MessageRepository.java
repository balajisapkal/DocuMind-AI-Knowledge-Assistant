package com.documind.repository;

import com.documind.entity.Message;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    @EntityGraph(attributePaths = "sources")
    List<Message> findByConversationIdOrderBySeq(UUID conversationId);

    /** The latest messages, newest first, without refused questions and their refusals. */
    List<Message> findByConversationIdAndBlockedFalseOrderBySeqDesc(UUID conversationId, Limit limit);
}
