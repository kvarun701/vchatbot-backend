package com.varun.demo.controller;

import com.varun.demo.model.ChatMessage;
import com.varun.demo.model.KnowledgeChunk;
import com.varun.demo.repository.ChatMessageRepository;
import com.varun.demo.service.ChatService;
import com.varun.demo.service.ChatService.ChatResponseDto;
import com.varun.demo.service.RagService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*", allowedHeaders = "*")
public class ChatController {

    private final ChatService chatService;
    private final RagService ragService;
    private final ChatMessageRepository chatMessageRepository;

    public ChatController(ChatService chatService, RagService ragService, ChatMessageRepository chatMessageRepository) {
        this.chatService = chatService;
        this.ragService = ragService;
        this.chatMessageRepository = chatMessageRepository;
    }

    /**
     * 📱 POST /api/chat
     * Endpoint for mobile clients to query the RAG chatbot.
     */
    @PostMapping("/chat")
    public ResponseEntity<ChatResponseDto> queryChatbot(@RequestBody ChatRequestDto request) {
        if (request.message() == null || request.message().trim().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        
        // Default to a fallback sessionId if not specified
        String sessionId = (request.sessionId() == null || request.sessionId().trim().isEmpty()) 
                ? "default-session" 
                : request.sessionId();

        ChatResponseDto response = chatService.processChatMessage(request.message(), sessionId);
        return ResponseEntity.ok(response);
    }

    /**
     * 📱 GET /api/chat/history
     * Retrieve chronological history of a specific conversation session.
     */
    @GetMapping("/chat/history")
    public ResponseEntity<List<ChatMessage>> getSessionHistory(@RequestParam String sessionId) {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        List<ChatMessage> history = chatMessageRepository.findBySessionIdOrderByTimestampAsc(sessionId);
        return ResponseEntity.ok(history);
    }

    /**
     * 📱 GET /api/chat/sessions
     * Retrieve a unique list of active chat sessions.
     */
    @GetMapping("/chat/sessions")
    public ResponseEntity<List<String>> getActiveSessions() {
        List<String> sessions = chatMessageRepository.findDistinctSessionIds();
        return ResponseEntity.ok(sessions);
    }

    /**
     * 📂 POST /api/knowledge/ingest
     * Ingest raw documents into the knowledge base (chunks them, generates vectors, and saves to database).
     */
    @PostMapping("/knowledge/ingest")
    public ResponseEntity<IngestResponseDto> ingestDocument(@RequestBody IngestRequestDto request) {
        if (request.content() == null || request.content().trim().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        String title = (request.title() == null || request.title().trim().isEmpty()) 
                ? "Untitled Document" 
                : request.title();

        int chunksCreated = ragService.ingestDocument(title, request.content());
        return ResponseEntity.ok(new IngestResponseDto("success", chunksCreated));
    }

    /**
     * 📂 GET /api/knowledge/chunks
     * Returns list of saved knowledge chunks without heavy raw float arrays (clean JSON for mobile UI).
     */
    @GetMapping("/knowledge/chunks")
    public ResponseEntity<List<ChunkDisplayDto>> getStoredChunks() {
        List<KnowledgeChunk> chunks = ragService.getAllChunks();
        List<ChunkDisplayDto> displayDtos = chunks.stream()
                .map(c -> new ChunkDisplayDto(
                        c.getId(), 
                        c.getTitle(), 
                        c.getContent(), 
                        c.getEmbedding() != null ? c.getEmbedding().length : 0
                ))
                .collect(Collectors.toList());
        return ResponseEntity.ok(displayDtos);
    }

    /**
     * 📱 DELETE /api/chat/history
     * Clears conversational history for a specific session identifier.
     */
    @DeleteMapping("/chat/history")
    public ResponseEntity<Void> deleteSessionHistory(@RequestParam String sessionId) {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        chatMessageRepository.deleteBySessionId(sessionId);
        return ResponseEntity.noContent().build();
    }

    /**
     * 📱 DELETE /api/chat/sessions
     * Clears all session histories and conversational memory completely.
     */
    @DeleteMapping("/chat/sessions")
    public ResponseEntity<Void> clearAllSessions() {
        chatMessageRepository.deleteAll();
        return ResponseEntity.noContent().build();
    }

    /**
     * 📂 DELETE /api/knowledge/chunks/{id}
     * Deletes a specific knowledge segment from the vector database by its ID.
     */
    @DeleteMapping("/knowledge/chunks/{id}")
    public ResponseEntity<Void> deleteKnowledgeChunk(@PathVariable Long id) {
        boolean deleted = ragService.deleteChunk(id);
        if (!deleted) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.noContent().build();
    }

    /**
     * 📂 DELETE /api/knowledge/chunks
     * Clears the entire knowledge base (all parsed text chunks and vectors).
     */
    @DeleteMapping("/knowledge/chunks")
    public ResponseEntity<Void> clearAllChunks() {
        ragService.deleteAllChunks();
        return ResponseEntity.noContent().build();
    }

    // --- API Request and Response DTOs ---

    public record ChatRequestDto(String message, String sessionId) {}

    public record IngestRequestDto(String title, String content) {}

    public record IngestResponseDto(String status, int chunksCreated) {}

    public record ChunkDisplayDto(Long id, String title, String content, int embeddingDimensions) {}
}
