package com.documind.controller;

import com.documind.dto.ChatRequest;
import com.documind.dto.ChatResponse;
import com.documind.dto.ConversationResponse;
import com.documind.dto.MessageResponse;
import com.documind.security.CurrentUserId;
import com.documind.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
@Tag(name = "Chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    @Operation(summary = "Ask a question about all documents or one document")
    public ChatResponse ask(@CurrentUserId UUID userId, @Valid @RequestBody ChatRequest request) {
        return chatService.ask(userId, request);
    }

    @GetMapping("/history")
    @Operation(summary = "List your past conversations, most recently updated first")
    public List<ConversationResponse> history(@CurrentUserId UUID userId) {
        return chatService.history(userId);
    }

    @GetMapping("/history/{conversationId}")
    @Operation(summary = "Get the messages of one conversation, oldest first")
    public List<MessageResponse> messages(
            @CurrentUserId UUID userId, @PathVariable("conversationId") UUID conversationId) {
        return chatService.messages(userId, conversationId);
    }
}
